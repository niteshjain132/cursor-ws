package com.nitesh.cmod.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "ingest_jobs")
public class IngestJobEntity {

  public enum Status {
    RUNNING,
    COMPLETED,
    FAILED
  }

  @Id
  private String id;

  private String reportId;

  private String sourceFileName;

  @Enumerated(EnumType.STRING)
  private Status status;

  private int splitCount;

  @Column(length = 2000)
  private String message;

  private Instant startedAt;
  private Instant finishedAt;

  /** Uploaded source object size in bytes (for volume widgets). */
  private Long sourceBytes;

  @PrePersist
  void onCreate() {
    if (startedAt == null) {
      startedAt = Instant.now();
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

  public String getSourceFileName() {
    return sourceFileName;
  }

  public void setSourceFileName(String sourceFileName) {
    this.sourceFileName = sourceFileName;
  }

  public Status getStatus() {
    return status;
  }

  public void setStatus(Status status) {
    this.status = status;
  }

  public int getSplitCount() {
    return splitCount;
  }

  public void setSplitCount(int splitCount) {
    this.splitCount = splitCount;
  }

  public String getMessage() {
    return message;
  }

  public void setMessage(String message) {
    this.message = message;
  }

  public Instant getStartedAt() {
    return startedAt;
  }

  public void setStartedAt(Instant startedAt) {
    this.startedAt = startedAt;
  }

  public Instant getFinishedAt() {
    return finishedAt;
  }

  public void setFinishedAt(Instant finishedAt) {
    this.finishedAt = finishedAt;
  }

  public Long getSourceBytes() {
    return sourceBytes;
  }

  public void setSourceBytes(Long sourceBytes) {
    this.sourceBytes = sourceBytes;
  }
}
