package com.nitesh.cmod.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import java.util.ArrayList;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class ReportConfigRequest {

  @NotBlank
  private String reportId;

  private String name;

  private String description;

  @NotBlank
  private String headerPattern;

  @NotBlank
  private String businessDatePattern;

  @NotBlank
  private String pagePattern;

  /** Groups: 1=exchange, 2=firmId, 3=firmName, 4=profile */
  @NotBlank
  private String firmMetadataPattern;

  private String dateFormat = "MM/dd/yyyy";

  private List<String> supportedFormats = new ArrayList<>(List.of("TEXT", "HTML", "PDF", "CSV"));

  private CsvMapping csv;

  private boolean enabled = true;

  public String getReportId() {
    return reportId;
  }

  public void setReportId(String reportId) {
    this.reportId = reportId;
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

  public List<String> getSupportedFormats() {
    return supportedFormats;
  }

  public void setSupportedFormats(List<String> supportedFormats) {
    this.supportedFormats = supportedFormats;
  }

  public CsvMapping getCsv() {
    return csv;
  }

  public void setCsv(CsvMapping csv) {
    this.csv = csv;
  }

  public boolean isEnabled() {
    return enabled;
  }

  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }
}
