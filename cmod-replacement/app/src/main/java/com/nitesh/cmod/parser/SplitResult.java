package com.nitesh.cmod.parser;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** One firm-scoped split produced by the streaming parser. */
public class SplitResult {

  private final String reportId;
  private final String sourceFormat;
  private final LocalDate businessDate;
  private final String exchange;
  private final String firmId;
  private final String firmName;
  private final String profile;
  private final String relativePath;
  private final int pageCount;
  private final int recordCount;
  private final List<String> lines;

  public SplitResult(
      String reportId,
      String sourceFormat,
      LocalDate businessDate,
      String exchange,
      String firmId,
      String firmName,
      String profile,
      String relativePath,
      int pageCount,
      int recordCount,
      List<String> lines) {
    this.reportId = reportId;
    this.sourceFormat = sourceFormat;
    this.businessDate = businessDate;
    this.exchange = exchange;
    this.firmId = firmId;
    this.firmName = firmName;
    this.profile = profile;
    this.relativePath = relativePath;
    this.pageCount = pageCount;
    this.recordCount = recordCount;
    this.lines = List.copyOf(lines);
  }

  public String getReportId() {
    return reportId;
  }

  public String getSourceFormat() {
    return sourceFormat;
  }

  public LocalDate getBusinessDate() {
    return businessDate;
  }

  public String getExchange() {
    return exchange;
  }

  public String getFirmId() {
    return firmId;
  }

  public String getFirmName() {
    return firmName;
  }

  public String getProfile() {
    return profile;
  }

  public String getRelativePath() {
    return relativePath;
  }

  public int getPageCount() {
    return pageCount;
  }

  public int getRecordCount() {
    return recordCount;
  }

  public List<String> getLines() {
    return lines;
  }

  public static Builder builder() {
    return new Builder();
  }

  public static final class Builder {
    private String reportId;
    private String sourceFormat;
    private LocalDate businessDate;
    private String exchange;
    private String firmId;
    private String firmName;
    private String profile;
    private String relativePath;
    private int pageCount;
    private int recordCount;
    private List<String> lines = new ArrayList<>();

    public Builder reportId(String reportId) {
      this.reportId = reportId;
      return this;
    }

    public Builder sourceFormat(String sourceFormat) {
      this.sourceFormat = sourceFormat;
      return this;
    }

    public Builder businessDate(LocalDate businessDate) {
      this.businessDate = businessDate;
      return this;
    }

    public Builder exchange(String exchange) {
      this.exchange = exchange;
      return this;
    }

    public Builder firmId(String firmId) {
      this.firmId = firmId;
      return this;
    }

    public Builder firmName(String firmName) {
      this.firmName = firmName;
      return this;
    }

    public Builder profile(String profile) {
      this.profile = profile;
      return this;
    }

    public Builder relativePath(String relativePath) {
      this.relativePath = relativePath;
      return this;
    }

    public Builder pageCount(int pageCount) {
      this.pageCount = pageCount;
      return this;
    }

    public Builder recordCount(int recordCount) {
      this.recordCount = recordCount;
      return this;
    }

    public Builder lines(List<String> lines) {
      this.lines = lines;
      return this;
    }

    public SplitResult build() {
      return new SplitResult(
          reportId,
          sourceFormat,
          businessDate,
          exchange,
          firmId,
          firmName,
          profile,
          relativePath,
          pageCount,
          recordCount,
          lines);
    }
  }
}
