package com.nitesh.cmod.parser;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nitesh.cmod.domain.ReportConfigEntity;
import com.nitesh.cmod.dto.ReportConfigRequest;
import com.nitesh.cmod.dto.triggers.FirmTrigger;
import com.nitesh.cmod.dto.triggers.PdfBBox;
import com.nitesh.cmod.dto.triggers.SplitTriggers;
import com.nitesh.cmod.dto.triggers.TriggerPattern;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Builds a {@link StreamingReportSplitter.CompiledConfig} from either dynamic {@code triggers} or
 * legacy flat pattern columns.
 */
public final class SplitTriggersCompiler {

  private static final ObjectMapper MAPPER = new ObjectMapper();

  /** Classic POS591 capture-group order used when flat patterns have no triggers.fields. */
  public static final Map<String, Object> DEFAULT_FIRM_FIELDS =
      Map.of(
          "exchange", 1,
          "firmId", 2,
          "firmName", 3,
          "profile", 4);

  private SplitTriggersCompiler() {}

  public static StreamingReportSplitter.CompiledConfig compile(ReportConfigEntity entity) {
    SplitTriggers triggers = readTriggers(entity.getRawJson());
    return compile(entity.getReportId(), entity, triggers);
  }

  public static StreamingReportSplitter.CompiledConfig compile(
      String reportId, ReportConfigEntity entity, SplitTriggers triggers) {
    ResolvedPatterns resolved = resolve(entity, triggers);
    DateTimeFormatter formatter =
        DateTimeFormatter.ofPattern(resolved.dateFormat(), Locale.US);
    Pattern dataRow =
        resolved.dataRowPattern() == null || resolved.dataRowPattern().isBlank()
            ? null
            : Pattern.compile(resolved.dataRowPattern());
    return new StreamingReportSplitter.CompiledConfig(
        reportId,
        Pattern.compile(resolved.headerPattern()),
        Pattern.compile(resolved.businessDatePattern()),
        resolved.businessDateGroup(),
        formatter,
        Pattern.compile(resolved.pagePattern()),
        resolved.pageGroup(),
        Pattern.compile(resolved.firmPattern()),
        Map.copyOf(resolved.firmFields()),
        resolved.splitOn(),
        dataRow,
        resolved.firmPdfRegion());
  }

  public static SplitTriggers readTriggers(String rawJson) {
    if (rawJson == null || rawJson.isBlank()) {
      return null;
    }
    try {
      ReportConfigRequest req = MAPPER.readValue(rawJson, ReportConfigRequest.class);
      SplitTriggers t = req.getTriggers();
      return t != null && t.isPresent() ? t : null;
    } catch (Exception e) {
      return null;
    }
  }

  public static ResolvedPatterns resolve(ReportConfigEntity entity, SplitTriggers triggers) {
    if (triggers != null && triggers.isPresent()) {
      return fromTriggers(triggers, entity == null ? null : entity.getDateFormat());
    }
    return fromFlat(entity);
  }

  public static ResolvedPatterns resolve(ReportConfigRequest request) {
    if (request.getTriggers() != null && request.getTriggers().isPresent()) {
      return fromTriggers(request.getTriggers(), request.getDateFormat());
    }
    ReportConfigEntity flat = new ReportConfigEntity();
    flat.setHeaderPattern(request.getHeaderPattern());
    flat.setBusinessDatePattern(request.getBusinessDatePattern());
    flat.setPagePattern(request.getPagePattern());
    flat.setFirmMetadataPattern(request.getFirmMetadataPattern());
    flat.setDateFormat(request.getDateFormat());
    return fromFlat(flat);
  }

  /** Apply resolved patterns onto entity columns for backward-compatible storage / UI. */
  public static void applyResolvedToEntity(ReportConfigEntity entity, ResolvedPatterns resolved) {
    entity.setHeaderPattern(resolved.headerPattern());
    entity.setBusinessDatePattern(resolved.businessDatePattern());
    entity.setPagePattern(resolved.pagePattern());
    entity.setFirmMetadataPattern(resolved.firmPattern());
    entity.setDateFormat(resolved.dateFormat());
  }

  /** Mirror resolved values onto the request so rawJson stays self-consistent. */
  public static void applyResolvedToRequest(ReportConfigRequest request, ResolvedPatterns resolved) {
    request.setHeaderPattern(resolved.headerPattern());
    request.setBusinessDatePattern(resolved.businessDatePattern());
    request.setPagePattern(resolved.pagePattern());
    request.setFirmMetadataPattern(resolved.firmPattern());
    request.setDateFormat(resolved.dateFormat());
  }

  private static ResolvedPatterns fromTriggers(SplitTriggers triggers, String fallbackDateFormat) {
    TriggerPattern header = require(triggers.getHeader(), "triggers.header");
    TriggerPattern businessDate = require(triggers.getBusinessDate(), "triggers.businessDate");
    TriggerPattern page = require(triggers.getPage(), "triggers.page");
    FirmTrigger firm = triggers.getFirm();
    if (firm == null || firm.getPattern() == null || firm.getPattern().isBlank()) {
      throw new IllegalArgumentException("triggers.firm.pattern is required");
    }

    String dateFormat =
        businessDate.getDateFormat() != null && !businessDate.getDateFormat().isBlank()
            ? businessDate.getDateFormat().trim()
            : (fallbackDateFormat == null || fallbackDateFormat.isBlank()
                ? "MM/dd/yyyy"
                : fallbackDateFormat.trim());

    Map<String, Object> fields = new LinkedHashMap<>();
    if (firm.getFields() != null) {
      fields.putAll(firm.getFields());
    }
    if (fields.isEmpty()) {
      fields.putAll(DEFAULT_FIRM_FIELDS);
    }

    String dataRow =
        triggers.getDataRow() != null && triggers.getDataRow().getPattern() != null
            ? triggers.getDataRow().getPattern()
            : null;

    String splitOn =
        triggers.getSplitOn() == null || triggers.getSplitOn().isBlank()
            ? "firmId"
            : triggers.getSplitOn().trim();

    PdfBBox firmRegion = firm.getPdfRegion();
    if (firmRegion == null
        && triggers.getPdfRegions() != null
        && triggers.getPdfRegions().containsKey("firmHeader")) {
      firmRegion = triggers.getPdfRegions().get("firmHeader");
    }

    return new ResolvedPatterns(
        header.getPattern().trim(),
        businessDate.getPattern().trim(),
        groupOrDefault(businessDate.getGroup(), 1),
        page.getPattern().trim(),
        groupOrDefault(page.getGroup(), 1),
        firm.getPattern().trim(),
        fields,
        splitOn,
        dateFormat,
        dataRow,
        firmRegion);
  }

  private static ResolvedPatterns fromFlat(ReportConfigEntity entity) {
    if (entity == null) {
      throw new IllegalArgumentException("Report config is required");
    }
    requireNonBlank(entity.getHeaderPattern(), "headerPattern");
    requireNonBlank(entity.getBusinessDatePattern(), "businessDatePattern");
    requireNonBlank(entity.getPagePattern(), "pagePattern");
    requireNonBlank(entity.getFirmMetadataPattern(), "firmMetadataPattern");
    String dateFormat =
        entity.getDateFormat() == null || entity.getDateFormat().isBlank()
            ? "MM/dd/yyyy"
            : entity.getDateFormat().trim();
    return new ResolvedPatterns(
        entity.getHeaderPattern().trim(),
        entity.getBusinessDatePattern().trim(),
        1,
        entity.getPagePattern().trim(),
        1,
        entity.getFirmMetadataPattern().trim(),
        new LinkedHashMap<>(DEFAULT_FIRM_FIELDS),
        "firmId",
        dateFormat,
        null,
        null);
  }

  private static TriggerPattern require(TriggerPattern pattern, String label) {
    if (pattern == null || pattern.getPattern() == null || pattern.getPattern().isBlank()) {
      throw new IllegalArgumentException(label + ".pattern is required");
    }
    return pattern;
  }

  private static void requireNonBlank(String value, String field) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException(field + " is required for TEXT/HTML/PDF configs");
    }
  }

  private static int groupOrDefault(Integer group, int defaultGroup) {
    return group == null || group < 0 ? defaultGroup : group;
  }

  public record ResolvedPatterns(
      String headerPattern,
      String businessDatePattern,
      int businessDateGroup,
      String pagePattern,
      int pageGroup,
      String firmPattern,
      Map<String, Object> firmFields,
      String splitOn,
      String dateFormat,
      String dataRowPattern,
      PdfBBox firmPdfRegion) {}
}
