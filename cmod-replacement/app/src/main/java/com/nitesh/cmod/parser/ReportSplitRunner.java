package com.nitesh.cmod.parser;

import com.nitesh.cmod.domain.ReportConfigEntity;
import com.nitesh.cmod.parser.format.PdfRegionLineExtractor;
import com.nitesh.cmod.parser.format.ReportFormat;
import com.nitesh.cmod.parser.format.ReportFormatDetector;
import com.nitesh.cmod.parser.format.ReportLineExtractor;
import com.nitesh.cmod.sidecar.PythonSidecarClient;
import com.nitesh.cmod.storage.GcsPathBuilder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Compiles onboarded JSON config and runs format-aware streaming splits. */
@Service
public class ReportSplitRunner {

  private static final Logger log = LoggerFactory.getLogger(ReportSplitRunner.class);

  private final PythonSidecarClient pythonSidecarClient;

  public ReportSplitRunner(PythonSidecarClient pythonSidecarClient) {
    this.pythonSidecarClient = pythonSidecarClient;
  }

  public StreamingReportSplitter.CompiledConfig compile(ReportConfigEntity config) {
    return SplitTriggersCompiler.compile(config);
  }

  public List<SplitResult> splitToDirectory(
      ReportConfigEntity config,
      Path sourceFile,
      Path splitsRoot,
      String originalFilename,
      String contentType)
      throws Exception {
    String name = originalFilename != null ? originalFilename : sourceFile.getFileName().toString();
    ReportFormat configured = ReportFormat.parse(config.getFormat());
    String inputPattern = ReadyFilenameParser.normalizePattern(config.getInputFilenamePattern());

    // Landing/claim names take format from onboarded config only (pattern may include .csv etc.).
    if (!ReadyFilenameParser.matches(name, inputPattern)) {
      ReportFormat detected = ReportFormatDetector.detect(name, contentType);
      ReportFormatDetector.assertMatchesConfig(detected, configured.name());
    }

    return splitWithConfiguredFormat(config, sourceFile, splitsRoot, configured, name, inputPattern);
  }

  private List<SplitResult> splitWithConfiguredFormat(
      ReportConfigEntity config,
      Path sourceFile,
      Path splitsRoot,
      ReportFormat configured,
      String originalFilename,
      String inputPattern)
      throws Exception {
    LocalDate businessDate = LocalDate.now();
    String exchange = "";
    if (ReadyFilenameParser.matches(originalFilename, inputPattern)) {
      ReadyFilenameParser.ParsedReadyFile parsed =
          ReadyFilenameParser.parse(originalFilename, inputPattern);
      businessDate = parsed.businessDate();
      exchange = parsed.exchange();
    }

    if (configured == ReportFormat.CSV) {
      List<SplitResult> splits =
          CsvFirmSplitter.split(config, sourceFile, splitsRoot, businessDate);
      return annotateFormat(annotateExchange(splits, exchange), configured.name());
    }

    return splitLineOriented(config, sourceFile, splitsRoot, configured, businessDate, exchange);
  }

  private List<SplitResult> splitLineOriented(
      ReportConfigEntity config,
      Path sourceFile,
      Path splitsRoot,
      ReportFormat format,
      LocalDate fallbackDate,
      String fallbackExchange)
      throws Exception {
    StreamingReportSplitter.CompiledConfig compiled = compile(config);
    List<SplitResult> results = new ArrayList<>();

    StreamingReportSplitter splitter =
        new StreamingReportSplitter(
            compiled,
            firm -> {
              LocalDate date = firm.businessDate != null ? firm.businessDate : fallbackDate;
              String leaf =
                  SplitFilenamePattern.render(
                      SplitFilenamePattern.DEFAULT_CSV,
                      firm.reportId,
                      format.name(),
                      "firm_id",
                      firm.firmId,
                      date,
                      firm.subId);
              firm.relativePath = GcsPathBuilder.splitObjectKey(firm.reportId, date, leaf);
            },
            () ->
                new StreamingReportSplitter.SplitSink() {
                  private StreamingReportSplitter.ActiveFirm firm;
                  private java.io.BufferedWriter writer;

                  @Override
                  public void open(StreamingReportSplitter.ActiveFirm firm) throws Exception {
                    this.firm = firm;
                    Path out = splitsRoot.resolve(firm.relativePath);
                    Files.createDirectories(out.getParent());
                    writer =
                        Files.newBufferedWriter(
                            out,
                            StandardCharsets.UTF_8,
                            StandardOpenOption.CREATE,
                            StandardOpenOption.TRUNCATE_EXISTING,
                            StandardOpenOption.WRITE);
                  }

                  @Override
                  public void writeLine(String line) throws Exception {
                    writer.write(line);
                    writer.newLine();
                  }

                  @Override
                  public SplitResult closeAndBuild() throws Exception {
                    writer.flush();
                    writer.close();
                    String exch =
                        firm.exchange == null || firm.exchange.isBlank()
                            ? fallbackExchange
                            : firm.exchange;
                    SplitResult result =
                        SplitResult.builder()
                            .reportId(firm.reportId)
                            .sourceFormat(format.name())
                            .businessDate(firm.businessDate)
                            .exchange(exch == null ? "" : exch)
                            .firmId(firm.firmId)
                            .firmName(firm.firmName)
                            .profile(firm.profile)
                            .relativePath(firm.relativePath)
                            .pageCount(Math.max(1, firm.pageCount))
                            .recordCount(firm.recordCount)
                            .lines(List.of())
                            .build();
                    results.add(result);
                    return result;
                  }

                  @Override
                  public void close() throws Exception {
                    if (writer != null) {
                      writer.close();
                    }
                  }
                });

    try (Stream<String> lines = resolveLines(sourceFile, format, compiled)) {
      for (String line : (Iterable<String>) lines::iterator) {
        splitter.processLine(line);
      }
    }
    splitter.finish();
    return results;
  }

  private Stream<String> resolveLines(
      Path sourceFile,
      ReportFormat format,
      StreamingReportSplitter.CompiledConfig compiled)
      throws Exception {
    if (format == ReportFormat.PDF && compiled.firmPdfRegion() != null) {
      List<String> lines =
          PdfRegionLineExtractor.extract(
              sourceFile, compiled.firmPdfRegion(), compiled.headerPattern());
      log.info(
          "Using PDF region extractor for firm header bbox ({} lines)", lines.size());
      return lines.stream();
    }
    if ((format == ReportFormat.HTML || format == ReportFormat.PDF)
        && pythonSidecarClient.isEnabled()) {
      try {
        List<String> lines = pythonSidecarClient.extractLines(format, sourceFile);
        log.info("Using Python sidecar for {} ({} lines)", format, lines.size());
        return lines.stream();
      } catch (Exception e) {
        log.warn(
            "Python sidecar unavailable for {} ({}), falling back to Java extractor",
            format,
            e.getMessage());
      }
    }
    return ReportLineExtractor.lines(sourceFile, format);
  }

  private static List<SplitResult> annotateExchange(List<SplitResult> splits, String exchange) {
    if (exchange == null || exchange.isBlank()) {
      return splits;
    }
    List<SplitResult> out = new ArrayList<>(splits.size());
    for (SplitResult s : splits) {
      String exch =
          s.getExchange() == null || s.getExchange().isBlank() ? exchange : s.getExchange();
      out.add(
          SplitResult.builder()
              .reportId(s.getReportId())
              .sourceFormat(s.getSourceFormat())
              .businessDate(s.getBusinessDate())
              .exchange(exch)
              .firmId(s.getFirmId())
              .firmName(s.getFirmName())
              .profile(s.getProfile())
              .relativePath(s.getRelativePath())
              .pageCount(s.getPageCount())
              .recordCount(s.getRecordCount())
              .lines(s.getLines())
              .build());
    }
    return out;
  }

  private static List<SplitResult> annotateFormat(List<SplitResult> splits, String format) {
    List<SplitResult> out = new ArrayList<>(splits.size());
    for (SplitResult s : splits) {
      out.add(
          SplitResult.builder()
              .reportId(s.getReportId())
              .sourceFormat(format)
              .businessDate(s.getBusinessDate())
              .exchange(s.getExchange())
              .firmId(s.getFirmId())
              .firmName(s.getFirmName())
              .profile(s.getProfile())
              .relativePath(s.getRelativePath())
              .pageCount(s.getPageCount())
              .recordCount(s.getRecordCount())
              .lines(s.getLines())
              .build());
    }
    return out;
  }
}
