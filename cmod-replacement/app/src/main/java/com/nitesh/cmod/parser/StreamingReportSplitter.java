package com.nitesh.cmod.parser;

import com.nitesh.cmod.dto.triggers.PdfBBox;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Line-by-line state machine for fixed-width clearing reports.
 *
 * <p>Does not hold the whole source file. For each active firm it streams lines through a {@link
 * SplitSink} so callers can write to disk/GCS incrementally.
 *
 * <p>When a report header arrives during buffering, it is held until the following firm metadata
 * line is seen so a firm change does not leak the next page header into the previous split.
 *
 * <p>Firm field capture groups are driven by {@link CompiledConfig#firmFields()} (from config {@code
 * triggers}), not a hardcoded exchange/firmId/firmName/profile group order.
 */
public class StreamingReportSplitter {

  public enum State {
    HEADER_SEARCH,
    METADATA_EXTRACTION,
    RECORD_BUFFERING
  }

  public interface SplitSink extends AutoCloseable {
    void open(ActiveFirm firm) throws Exception;

    void writeLine(String line) throws Exception;

    SplitResult closeAndBuild() throws Exception;
  }

  public record CompiledConfig(
      String reportId,
      Pattern headerPattern,
      Pattern businessDatePattern,
      int businessDateGroup,
      DateTimeFormatter dateFormatter,
      Pattern pagePattern,
      int pageGroup,
      Pattern firmMetadataPattern,
      Map<String, Object> firmFields,
      String splitOn,
      Pattern dataRowPattern,
      PdfBBox firmPdfRegion) {

    public CompiledConfig {
      firmFields = firmFields == null ? Map.of() : Map.copyOf(firmFields);
      splitOn = splitOn == null || splitOn.isBlank() ? "firmId" : splitOn;
    }
  }

  public static final class ActiveFirm {
    public String reportId;
    public LocalDate businessDate;
    public String exchange;
    public String firmId;
    public String firmName;
    public String profile;
    public int pageCount;
    public int recordCount;
    public int subId;
    public String relativePath;
  }

  private final CompiledConfig config;
  private final Consumer<ActiveFirm> pathAssigner;
  private final SplitSinkFactory sinkFactory;

  private State state = State.HEADER_SEARCH;
  private LocalDate currentBusinessDate;
  private int currentPage;
  private ActiveFirm active;
  private SplitSink sink;
  private final Map<String, Integer> subIdByFirm = new HashMap<>();
  private final List<String> pendingHeaderLines = new ArrayList<>();
  private int splitsProduced;

  @FunctionalInterface
  public interface SplitSinkFactory {
    SplitSink create() throws Exception;
  }

  public StreamingReportSplitter(
      CompiledConfig config, Consumer<ActiveFirm> pathAssigner, SplitSinkFactory sinkFactory) {
    this.config = Objects.requireNonNull(config);
    this.pathAssigner = Objects.requireNonNull(pathAssigner);
    this.sinkFactory = Objects.requireNonNull(sinkFactory);
  }

  public State getState() {
    return state;
  }

  public int getSplitsProduced() {
    return splitsProduced;
  }

  public void processLine(String line) throws Exception {
    switch (state) {
      case HEADER_SEARCH -> handleHeaderSearch(line);
      case METADATA_EXTRACTION -> handleMetadata(line);
      case RECORD_BUFFERING -> handleBuffering(line);
    }
  }

  public void finish() throws Exception {
    if (!pendingHeaderLines.isEmpty() && sink != null) {
      flushPendingHeadersToActive();
    }
    flushActive();
  }

  private void handleHeaderSearch(String line) {
    if (isHeader(line)) {
      extractHeaderFields(line);
      pendingHeaderLines.clear();
      pendingHeaderLines.add(line);
      state = State.METADATA_EXTRACTION;
    }
  }

  private void handleMetadata(String line) throws Exception {
    if (isHeader(line)) {
      extractHeaderFields(line);
      pendingHeaderLines.clear();
      pendingHeaderLines.add(line);
      return;
    }
    Matcher firm = config.firmMetadataPattern().matcher(line);
    if (firm.find()) {
      startFirm(firm, line, true);
      state = State.RECORD_BUFFERING;
    }
  }

  private void handleBuffering(String line) throws Exception {
    if (isHeader(line)) {
      // Hold header until we know whether the next firm line continues or switches.
      extractHeaderFields(line);
      pendingHeaderLines.clear();
      pendingHeaderLines.add(line);
      return;
    }

    Matcher firm = config.firmMetadataPattern().matcher(line);
    if (firm.find()) {
      String newFirmKey = FirmFieldExtractor.splitKey(firm, config.splitOn(), config.firmFields());
      if (active != null && !newFirmKey.equals(activeSplitKey())) {
        // Firm change: discard pending header from previous firm, start new with it.
        flushActive();
        startFirm(firm, line, true);
        state = State.RECORD_BUFFERING;
        return;
      }
      // Same firm continuation (new page): commit pending header into this firm.
      flushPendingHeadersToActive();
      sink.writeLine(line);
      return;
    }

    if (!pendingHeaderLines.isEmpty()) {
      // Non-firm content after a held header still belongs to the active firm (rare).
      flushPendingHeadersToActive();
    }
    sink.writeLine(line);
    if (looksLikeDataRow(line)) {
      active.recordCount++;
    }
  }

  private String activeSplitKey() {
    if (active == null) {
      return "";
    }
    return switch (config.splitOn()) {
      case "firmName" -> active.firmName == null ? "" : active.firmName;
      case "exchange" -> active.exchange == null ? "" : active.exchange;
      case "profile" -> active.profile == null ? "" : active.profile;
      default -> active.firmId == null ? "" : active.firmId;
    };
  }

  private void startFirm(Matcher firm, String firstLine, boolean includePendingHeader)
      throws Exception {
    active = new ActiveFirm();
    active.reportId = config.reportId();
    active.businessDate = currentBusinessDate;
    active.exchange = FirmFieldExtractor.extract(firm, "exchange", config.firmFields());
    active.firmId = FirmFieldExtractor.extract(firm, "firmId", config.firmFields());
    active.firmName = FirmFieldExtractor.extract(firm, "firmName", config.firmFields());
    active.profile = FirmFieldExtractor.extract(firm, "profile", config.firmFields());
    if (active.firmId == null || active.firmId.isBlank()) {
      active.firmId = FirmFieldExtractor.splitKey(firm, config.splitOn(), config.firmFields());
    }
    active.pageCount = 1;
    active.recordCount = 0;
    active.subId = subIdByFirm.merge(active.firmId, 1, Integer::sum);
    pathAssigner.accept(active);

    sink = sinkFactory.create();
    sink.open(active);
    if (includePendingHeader) {
      for (String headerLine : pendingHeaderLines) {
        sink.writeLine(headerLine);
      }
      pendingHeaderLines.clear();
    }
    sink.writeLine(firstLine);
  }

  private void flushPendingHeadersToActive() throws Exception {
    for (String headerLine : pendingHeaderLines) {
      sink.writeLine(headerLine);
      extractHeaderFields(headerLine);
      if (active != null && isHeader(headerLine)) {
        active.pageCount++;
      }
    }
    pendingHeaderLines.clear();
  }

  private void flushActive() throws Exception {
    if (sink == null || active == null) {
      return;
    }
    sink.closeAndBuild();
    splitsProduced++;
    sink = null;
    active = null;
  }

  private boolean isHeader(String line) {
    return config.headerPattern().matcher(line).find();
  }

  private void extractHeaderFields(String line) {
    Matcher dateMatcher = config.businessDatePattern().matcher(line);
    if (dateMatcher.find()) {
      int g = config.businessDateGroup();
      if (g >= 0 && g <= dateMatcher.groupCount()) {
        currentBusinessDate = LocalDate.parse(dateMatcher.group(g), config.dateFormatter());
      }
    }
    Matcher pageMatcher = config.pagePattern().matcher(line);
    if (pageMatcher.find()) {
      int g = config.pageGroup();
      if (g >= 0 && g <= pageMatcher.groupCount()) {
        currentPage = Integer.parseInt(pageMatcher.group(g));
      }
    }
  }

  private boolean looksLikeDataRow(String line) {
    if (config.dataRowPattern() != null) {
      return config.dataRowPattern().matcher(line).find();
    }
    String trimmed = line.trim();
    if (trimmed.isEmpty()) {
      return false;
    }
    if (trimmed.startsWith("-") || trimmed.startsWith("*")) {
      return false;
    }
    if (trimmed.toUpperCase(Locale.ROOT).contains("TRADE DATE")) {
      return false;
    }
    return trimmed.length() > 8 && Character.isDigit(trimmed.charAt(0));
  }
}
