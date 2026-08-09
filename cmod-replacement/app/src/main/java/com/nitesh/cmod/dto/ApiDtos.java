package com.nitesh.cmod.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class ApiDtos {

  private ApiDtos() {}

  public record ReportConfigResponse(
      String reportId,
      String format,
      String name,
      String description,
      String headerPattern,
      String businessDatePattern,
      String pagePattern,
      String firmMetadataPattern,
      String dateFormat,
      String splitColumnName,
      String outputSplitFilenamePattern,
      String inputFilenamePattern,
      boolean enabled,
      Instant createdAt,
      Instant updatedAt) {}

  public record SplitFileResponse(
      String id,
      String reportId,
      String sourceFormat,
      LocalDate businessDate,
      String exchange,
      String firmId,
      String firmName,
      String profile,
      String gcsPath,
      int pageCount,
      int recordCount,
      String sourceFileName,
      String jobId,
      Instant createdAt) {}

  public record IngestJobResponse(
      String id,
      String reportId,
      String sourceFileName,
      String status,
      int splitCount,
      String message,
      Instant startedAt,
      Instant finishedAt,
      List<SplitFileResponse> splits) {}

  /** One page of split-file content for the Navigator preview modal. */
  public record SplitContentPage(
      String id,
      String reportId,
      String firmId,
      String sourceFormat,
      int pageCount,
      int page,
      int totalPages,
      boolean paginated,
      String contentType,
      String content,
      String gcsPath) {}

  public record NamedCount(String name, long count) {}

  public record JobSummary(
      String id,
      String reportId,
      String sourceFileName,
      String status,
      int splitCount,
      String message,
      Instant startedAt,
      Instant finishedAt) {}

  public record DashboardStats(
      long jobsTotal,
      long jobsCompleted,
      long jobsFailed,
      long jobsRunning,
      double successRate,
      long splitsTotal,
      long pagesTotal,
      long recordsTotal,
      long configsTotal,
      long configsEnabled,
      long splitsLast24h,
      long jobsLast24h,
      List<NamedCount> splitsByFormat,
      List<NamedCount> splitsByReport,
      List<JobSummary> recentJobs) {}
}
