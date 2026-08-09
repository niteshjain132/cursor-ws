package com.nitesh.cmod.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(
    name = "split_files",
    indexes = {
      @Index(name = "idx_split_report", columnList = "reportId"),
      @Index(name = "idx_split_firm", columnList = "firmId"),
      @Index(name = "idx_split_exchange", columnList = "exchange"),
      @Index(name = "idx_split_bizdate", columnList = "businessDate"),
      @Index(name = "idx_split_format", columnList = "sourceFormat")
    })
public class SplitFileEntity {

  @Id
  private String id;

  @Column(nullable = false)
  private String reportId;

  private LocalDate businessDate;

  private String exchange;

  private String firmId;

  private String firmName;

  private String profile;

  /** Relative storage path under splits root, also used as logical GCS-style URI. */
  @Column(nullable = false, length = 1024)
  private String storagePath;

  /** Demo URI: gs://bucket/object — used for download resolution. */
  @Column(nullable = false, length = 1024)
  private String gcsPath;

  /** Source report format that produced this split: TEXT, HTML, PDF, CSV */
  @Column(nullable = false, length = 16)
  private String sourceFormat;

  private int pageCount;

  private int recordCount;

  private String sourceFileName;

  private String jobId;

  private Instant createdAt;

  @PrePersist
  void onCreate() {
    if (createdAt == null) {
      createdAt = Instant.now();
    }
  }

  public String getId() {
    return id;
  }

  public void setId(String id) {
    this.id = id;
  }

  public String getReportId() {
    return reportId;
  }

  public void setReportId(String reportId) {
    this.reportId = reportId;
  }

  public LocalDate getBusinessDate() {
    return businessDate;
  }

  public void setBusinessDate(LocalDate businessDate) {
    this.businessDate = businessDate;
  }

  public String getExchange() {
    return exchange;
  }

  public void setExchange(String exchange) {
    this.exchange = exchange;
  }

  public String getFirmId() {
    return firmId;
  }

  public void setFirmId(String firmId) {
    this.firmId = firmId;
  }

  public String getFirmName() {
    return firmName;
  }

  public void setFirmName(String firmName) {
    this.firmName = firmName;
  }

  public String getProfile() {
    return profile;
  }

  public void setProfile(String profile) {
    this.profile = profile;
  }

  public String getStoragePath() {
    return storagePath;
  }

  public void setStoragePath(String storagePath) {
    this.storagePath = storagePath;
  }

  public String getGcsPath() {
    return gcsPath;
  }

  public void setGcsPath(String gcsPath) {
    this.gcsPath = gcsPath;
  }

  public String getSourceFormat() {
    return sourceFormat;
  }

  public void setSourceFormat(String sourceFormat) {
    this.sourceFormat = sourceFormat;
  }

  public int getPageCount() {
    return pageCount;
  }

  public void setPageCount(int pageCount) {
    this.pageCount = pageCount;
  }

  public int getRecordCount() {
    return recordCount;
  }

  public void setRecordCount(int recordCount) {
    this.recordCount = recordCount;
  }

  public String getSourceFileName() {
    return sourceFileName;
  }

  public void setSourceFileName(String sourceFileName) {
    this.sourceFileName = sourceFileName;
  }

  public String getJobId() {
    return jobId;
  }

  public void setJobId(String jobId) {
    this.jobId = jobId;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(Instant createdAt) {
    this.createdAt = createdAt;
  }
}
