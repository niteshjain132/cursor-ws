package com.nitesh.cmod.service;

import com.nitesh.cmod.config.StorageProperties;
import com.nitesh.cmod.domain.IngestJobEntity;
import com.nitesh.cmod.domain.ReportConfigEntity;
import com.nitesh.cmod.domain.SplitFileEntity;
import com.nitesh.cmod.dto.ApiDtos.IngestJobResponse;
import com.nitesh.cmod.dto.ApiDtos.SplitFileResponse;
import com.nitesh.cmod.parser.ReportSplitRunner;
import com.nitesh.cmod.parser.SplitResult;
import com.nitesh.cmod.parser.format.FormatLabels;
import com.nitesh.cmod.parser.format.ReportFormat;
import com.nitesh.cmod.parser.format.ReportFormatDetector;
import com.nitesh.cmod.repository.IngestJobRepository;
import com.nitesh.cmod.repository.SplitFileRepository;
import com.nitesh.cmod.storage.ObjectStorage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReportIngestService {

  private final ReportConfigService reportConfigService;
  private final SplitFileRepository splitFileRepository;
  private final IngestJobRepository ingestJobRepository;
  private final StorageProperties storageProperties;
  private final ReportSplitRunner reportSplitRunner;
  private final ObjectStorage objectStorage;
  private final ExecutorService virtualThreadExecutor;

  public ReportIngestService(
      ReportConfigService reportConfigService,
      SplitFileRepository splitFileRepository,
      IngestJobRepository ingestJobRepository,
      StorageProperties storageProperties,
      ReportSplitRunner reportSplitRunner,
      ObjectStorage objectStorage,
      ExecutorService virtualThreadExecutor) {
    this.reportConfigService = reportConfigService;
    this.splitFileRepository = splitFileRepository;
    this.ingestJobRepository = ingestJobRepository;
    this.storageProperties = storageProperties;
    this.reportSplitRunner = reportSplitRunner;
    this.objectStorage = objectStorage;
    this.virtualThreadExecutor = virtualThreadExecutor;
  }

  @Transactional
  public IngestJobResponse ingest(String reportId, String format, MultipartFile file) {
    if (file == null || file.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Report file is required");
    }

    ReportConfigEntity config = reportConfigService.requireEnabled(reportId, format);
    String jobId = UUID.randomUUID().toString();
    String originalName =
        file.getOriginalFilename() == null ? "upload.bin" : file.getOriginalFilename();

    ReportFormat detected = ReportFormatDetector.detect(originalName, file.getContentType());
    ReportFormat expected = ReportFormat.parse(config.getFormat());
    if (detected != expected) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Uploaded file format "
              + detected
              + " does not match onboarded config format "
              + expected
              + " for reportId="
              + reportId
              + ". Onboard a separate config for each format.");
    }

    IngestJobEntity job = new IngestJobEntity();
    job.setId(jobId);
    job.setReportId(reportId);
    job.setSourceFileName(originalName);
    job.setStatus(IngestJobEntity.Status.RUNNING);
    job.setSplitCount(0);
    job.setStartedAt(Instant.now());
    ingestJobRepository.save(job);

    Path uploadPath = storageProperties.uploadsPath().resolve(jobId + "_" + sanitize(originalName));
    List<SplitFileResponse> splitResponses = new ArrayList<>();

    try {
      Files.copy(file.getInputStream(), uploadPath, StandardCopyOption.REPLACE_EXISTING);

      // Blocking split (+ optional Python sidecar) on a virtual thread (Project Loom).
      List<SplitResult> splits =
          virtualThreadExecutor
              .submit(
                  () ->
                      reportSplitRunner.splitToDirectory(
                          config,
                          uploadPath,
                          storageProperties.splitsPath(),
                          originalName,
                          file.getContentType()))
              .get();

      for (SplitResult split : splits) {
        Path localSplit = storageProperties.splitsPath().resolve(split.getRelativePath());
        String gcsUri = objectStorage.upload(split.getRelativePath(), localSplit);

        SplitFileEntity entity = new SplitFileEntity();
        entity.setId(UUID.randomUUID().toString());
        entity.setReportId(split.getReportId());
        entity.setSourceFormat(expected.name());
        entity.setBusinessDate(split.getBusinessDate());
        entity.setExchange(split.getExchange());
        entity.setFirmId(split.getFirmId());
        entity.setFirmName(split.getFirmName());
        entity.setProfile(split.getProfile());
        entity.setStoragePath(split.getRelativePath());
        entity.setGcsPath(gcsUri);
        entity.setPageCount(split.getPageCount());
        entity.setRecordCount(split.getRecordCount());
        entity.setSourceFileName(originalName);
        entity.setJobId(jobId);
        entity.setCreatedAt(Instant.now());
        splitFileRepository.save(entity);
        splitResponses.add(toSplitResponse(entity));
      }

      job.setStatus(IngestJobEntity.Status.COMPLETED);
      job.setSplitCount(splits.size());
      job.setMessage(
          "Config "
              + reportId
              + "/"
              + expected.name()
              + "; split into "
              + splits.size()
              + " firm report(s); metadata in DB; objects at gs://");
      job.setFinishedAt(Instant.now());
      ingestJobRepository.save(job);
      return toJobResponse(job, splitResponses);
    } catch (ResponseStatusException e) {
      failJob(job, e.getReason());
      throw e;
    } catch (Exception e) {
      failJob(job, e.getMessage());
      throw new ResponseStatusException(
          HttpStatus.INTERNAL_SERVER_ERROR, "Ingest failed: " + e.getMessage(), e);
    }
  }

  @Transactional(readOnly = true)
  public IngestJobResponse getJob(String jobId) {
    IngestJobEntity job =
        ingestJobRepository
            .findById(jobId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job not found: " + jobId));
    List<SplitFileResponse> splits =
        splitFileRepository.findAll().stream()
            .filter(s -> jobId.equals(s.getJobId()))
            .map(this::toSplitResponse)
            .toList();
    return toJobResponse(job, splits);
  }

  private void failJob(IngestJobEntity job, String message) {
    job.setStatus(IngestJobEntity.Status.FAILED);
    job.setMessage(message);
    job.setFinishedAt(Instant.now());
    ingestJobRepository.save(job);
  }

  private static String sanitize(String name) {
    return name.replaceAll("[^a-zA-Z0-9._-]", "_");
  }

  private SplitFileResponse toSplitResponse(SplitFileEntity e) {
    String format =
        FormatLabels.inferFromPaths(
            e.getSourceFormat(), e.getStoragePath(), e.getGcsPath(), e.getSourceFileName());
    return new SplitFileResponse(
        e.getId(),
        e.getReportId(),
        format,
        e.getBusinessDate(),
        e.getExchange(),
        e.getFirmId(),
        e.getFirmName(),
        e.getProfile(),
        e.getGcsPath(),
        e.getPageCount(),
        e.getRecordCount(),
        e.getSourceFileName(),
        e.getJobId(),
        e.getCreatedAt());
  }

  private IngestJobResponse toJobResponse(IngestJobEntity job, List<SplitFileResponse> splits) {
    return new IngestJobResponse(
        job.getId(),
        job.getReportId(),
        job.getSourceFileName(),
        job.getStatus().name(),
        job.getSplitCount(),
        job.getMessage(),
        job.getStartedAt(),
        job.getFinishedAt(),
        splits);
  }
}
