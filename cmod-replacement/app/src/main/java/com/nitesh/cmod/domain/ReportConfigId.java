package com.nitesh.cmod.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class ReportConfigId implements Serializable {

  @Column(nullable = false, length = 128)
  private String reportId;

  /** Single format for this config: TEXT, HTML, PDF, or CSV */
  @Column(nullable = false, length = 16)
  private String format;

  public ReportConfigId() {}

  public ReportConfigId(String reportId, String format) {
    this.reportId = reportId;
    this.format = format;
  }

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

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof ReportConfigId that)) {
      return false;
    }
    return Objects.equals(reportId, that.reportId) && Objects.equals(format, that.format);
  }

  @Override
  public int hashCode() {
    return Objects.hash(reportId, format);
  }

  @Override
  public String toString() {
    return reportId + ":" + format;
  }
}
