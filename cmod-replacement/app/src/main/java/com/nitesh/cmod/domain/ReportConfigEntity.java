package com.nitesh.cmod.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "report_configs")
public class ReportConfigEntity {

  @Id
  private String reportId;

  private String name;

  @Column(length = 1024)
  private String description;

  /** Regex that identifies a report header line (must match). */
  @Column(nullable = false, length = 1024)
  private String headerPattern;

  /** Capture group 1 = business date string. */
  @Column(nullable = false, length = 1024)
  private String businessDatePattern;

  /** Capture group 1 = page number. */
  @Column(nullable = false, length = 1024)
  private String pagePattern;

  /**
   * Capture groups: 1=exchange, 2=firmId, 3=firmName, 4=profile.
   */
  @Column(nullable = false, length = 2048)
  private String firmMetadataPattern;

  /** Input date format in the report, e.g. MM/dd/yyyy */
  @Column(nullable = false)
  private String dateFormat = "MM/dd/yyyy";

  /** Comma-separated formats: TEXT,HTML,PDF,CSV */
  @Column(length = 128)
  private String supportedFormats = "TEXT,HTML,PDF,CSV";

  /** JSON blob for CSV column mapping. */
  @Lob
  @Column(columnDefinition = "CLOB")
  private String csvMappingJson;

  private boolean enabled = true;

  @Lob
  @Column(columnDefinition = "CLOB")
  private String rawJson;

  private Instant createdAt;
  private Instant updatedAt;

  @PrePersist
  void onCreate() {
    Instant now = Instant.now();
    if (createdAt == null) {
      createdAt = now;
    }
    updatedAt = now;
  }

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

  public String getSupportedFormats() {
    return supportedFormats;
  }

  public void setSupportedFormats(String supportedFormats) {
    this.supportedFormats = supportedFormats;
  }

  public String getCsvMappingJson() {
    return csvMappingJson;
  }

  public void setCsvMappingJson(String csvMappingJson) {
    this.csvMappingJson = csvMappingJson;
  }

  public boolean isEnabled() {
    return enabled;
  }

  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }

  public String getRawJson() {
    return rawJson;
  }

  public void setRawJson(String rawJson) {
    this.rawJson = rawJson;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(Instant createdAt) {
    this.createdAt = createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public void setUpdatedAt(Instant updatedAt) {
    this.updatedAt = updatedAt;
  }
}
