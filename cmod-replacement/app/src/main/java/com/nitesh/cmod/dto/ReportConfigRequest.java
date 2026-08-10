package com.nitesh.cmod.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.nitesh.cmod.dto.triggers.SplitTriggers;
import jakarta.validation.constraints.NotBlank;

@JsonIgnoreProperties(ignoreUnknown = true)
public class ReportConfigRequest {

  @NotBlank
  private String reportId;

  /** Exactly one format per config: TEXT, HTML, PDF, or CSV */
  @NotBlank
  private String format;

  private String name;

  private String description;

  /**
   * Preferred for TEXT / HTML / PDF: dynamic split patterns, field maps, and optional PDF
   * coordinates. When present, flat {@code *Pattern} fields are derived from it.
   */
  private SplitTriggers triggers;

  /**
   * Legacy flat header regex. Required for TEXT/HTML/PDF when {@link #triggers} is absent.
   * Ignored for CSV.
   */
  private String headerPattern;

  /**
   * Legacy flat business-date regex. Required for TEXT/HTML/PDF when {@link #triggers} is absent.
   * Ignored for CSV.
   */
  private String businessDatePattern;

  /**
   * Legacy flat page regex. Required for TEXT/HTML/PDF when {@link #triggers} is absent. Ignored
   * for CSV.
   */
  private String pagePattern;

  /**
   * Legacy firm line regex. Prefer {@code triggers.firm} with a dynamic {@code fields} map.
   * Required for TEXT/HTML/PDF when {@link #triggers} is absent.
   */
  private String firmMetadataPattern;

  private String dateFormat = "MM/dd/yyyy";

  /** Required for CSV: column used to split the file into one output per distinct value. */
  @JsonAlias("split_column_name")
  private String splitColumnName;

  /**
   * Optional for CSV. **Filename only** (no directories). Example: {@code
   * {reportId}.[firm_id].yyyyMMdd} → {@code nite001.445.20260809}. GCS folder is derived from the
   * date in the report filename.
   */
  @JsonAlias("output_split_filename_pattern")
  private String outputSplitFilenamePattern;

  /**
   * Landing filename pattern. Tokens: {@code {reportId}} {@code {exchange}} {@code {yyyyMMdd}}
   * {@code {status}}. Example: {@code {reportId}.{exchange}.{yyyyMMdd}.{status}.csv}
   */
  @JsonAlias("input_filename_pattern")
  private String inputFilenamePattern;

  private boolean enabled = true;

  public String getReportId() {
    return reportId;
  }

  public void setReportId(String reportId) {
    this.reportId = reportId;
  }

  public String getFormat() {
    return format;
  }

  public void setFormat(String format) {
    this.format = format;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }

  public SplitTriggers getTriggers() {
    return triggers;
  }

  public void setTriggers(SplitTriggers triggers) {
    this.triggers = triggers;
  }

  public String getHeaderPattern() {
    return headerPattern;
  }

  public void setHeaderPattern(String headerPattern) {
    this.headerPattern = headerPattern;
  }

  public String getBusinessDatePattern() {
    return businessDatePattern;
  }

  public void setBusinessDatePattern(String businessDatePattern) {
    this.businessDatePattern = businessDatePattern;
  }

  public String getPagePattern() {
    return pagePattern;
  }

  public void setPagePattern(String pagePattern) {
    this.pagePattern = pagePattern;
  }

  public String getFirmMetadataPattern() {
    return firmMetadataPattern;
  }

  public void setFirmMetadataPattern(String firmMetadataPattern) {
    this.firmMetadataPattern = firmMetadataPattern;
  }

  public String getDateFormat() {
    return dateFormat;
  }

  public void setDateFormat(String dateFormat) {
    this.dateFormat = dateFormat;
  }

  public String getSplitColumnName() {
    return splitColumnName;
  }

  public void setSplitColumnName(String splitColumnName) {
    this.splitColumnName = splitColumnName;
  }

  public String getOutputSplitFilenamePattern() {
    return outputSplitFilenamePattern;
  }

  public void setOutputSplitFilenamePattern(String outputSplitFilenamePattern) {
    this.outputSplitFilenamePattern = outputSplitFilenamePattern;
  }

  public String getInputFilenamePattern() {
    return inputFilenamePattern;
  }

  public void setInputFilenamePattern(String inputFilenamePattern) {
    this.inputFilenamePattern = inputFilenamePattern;
  }

  public boolean isEnabled() {
    return enabled;
  }

  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }
}
