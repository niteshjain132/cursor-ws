package com.nitesh.cmod.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

@JsonIgnoreProperties(ignoreUnknown = true)
public class GcsObjectRequest {

  @NotBlank
  private String reportId;

  @NotNull
  private LocalDate businessDate;

  /**
   * Leaf filename under the date folder, e.g. {@code NITE001.NASDAQ.20260809.done} or {@code
   * split/nite001.222.20260809}.
   */
  @NotBlank
  private String filename;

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

  public String getFilename() {
    return filename;
  }

  public void setFilename(String filename) {
    this.filename = filename;
  }
}
