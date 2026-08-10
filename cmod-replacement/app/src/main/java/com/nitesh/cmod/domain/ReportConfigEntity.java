package com.nitesh.cmod.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Lob;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "report_configs")
public class ReportConfigEntity {

  @EmbeddedId
  private ReportConfigId id;

  private String name;

  @Column(length = 1024)
  private String description;

  /**
   * Regex that identifies a report header line. Required for TEXT/HTML/PDF when triggers are
   * absent (also populated from {@code triggers.header} on upsert).
   */
  @Column(length = 1024)
  private String headerPattern;

  /** Capture group for business date. Prefer {@code triggers.businessDate}. */
  @Column(length = 1024)
  private String businessDatePattern;

  /** Capture group for page number. Prefer {@code triggers.page}. */
  @Column(length = 1024)
  private String pagePattern;

  /**
   * Firm metadata line regex. Prefer {@code triggers.firm} with a dynamic {@code fields} map.
   * Legacy default group order when using flat fields only: 1=exchange, 2=firmId, 3=firmName,
   * 4=profile.
   */
  @Column(length = 2048)
  private String firmMetadataPattern;

  /** Input date format in line-oriented reports, e.g. MM/dd/yyyy */
  @Column
  private String dateFormat = "MM/dd/yyyy";

  /** CSV: column whose distinct values drive the split. */
  @Column(length = 256)
  private String splitColumnName;

  /**
   * CSV: leaf output filename pattern only (no directories), e.g. {@code
   * {reportId}.[firm_id].yyyyMMdd}. Storage path is built from the report filename date.
   */
  @Column(length = 1024)
  private String outputSplitFilenamePattern;

  /**
   * Landing input filename pattern with tokens {@code {reportId}} {@code {exchange}} {@code
   * {yyyyMMdd}} {@code {status}}. Example: {@code {reportId}.{exchange}.{yyyyMMdd}.{status}.csv}
   */
  @Column(length = 1024)
  private String inputFilenamePattern;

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

  public ReportConfigId getId() {
    return id;
  }

  public void setId(ReportConfigId id) {
    this.id = id;
  }

  public String getReportId() {
    return id == null ? null : id.getReportId();
  }

  public String getFormat() {
    return id == null ? null : id.getFormat();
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
