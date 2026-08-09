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
}
