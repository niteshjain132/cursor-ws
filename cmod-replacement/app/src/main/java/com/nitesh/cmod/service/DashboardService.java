package com.nitesh.cmod.service;

import com.nitesh.cmod.domain.IngestJobEntity;
import com.nitesh.cmod.domain.SplitFileEntity;
import com.nitesh.cmod.dto.ApiDtos.DashboardStats;
import com.nitesh.cmod.dto.ApiDtos.JobSummary;
import com.nitesh.cmod.dto.ApiDtos.NamedCount;
import com.nitesh.cmod.parser.format.FormatLabels;
import com.nitesh.cmod.repository.IngestJobRepository;
import com.nitesh.cmod.repository.ReportConfigRepository;
import com.nitesh.cmod.repository.SplitFileRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {

  private final IngestJobRepository ingestJobRepository;
  private final SplitFileRepository splitFileRepository;
  private final ReportConfigRepository reportConfigRepository;

  public DashboardService(
      IngestJobRepository ingestJobRepository,
      SplitFileRepository splitFileRepository,
      ReportConfigRepository reportConfigRepository) {
    this.ingestJobRepository = ingestJobRepository;
    this.splitFileRepository = splitFileRepository;
    this.reportConfigRepository = reportConfigRepository;
  }

  @Transactional(readOnly = true)
  public DashboardStats stats() {
    List<IngestJobEntity> jobs = ingestJobRepository.findAll();
    List<SplitFileEntity> splits = splitFileRepository.findAll();
    Instant since = Instant.now().minus(24, ChronoUnit.HOURS);

    long completed =
        jobs.stream().filter(j -> j.getStatus() == IngestJobEntity.Status.COMPLETED).count();
    long failed =
        jobs.stream().filter(j -> j.getStatus() == IngestJobEntity.Status.FAILED).count();
    long running =
        jobs.stream().filter(j -> j.getStatus() == IngestJobEntity.Status.RUNNING).count();
    long jobsTotal = jobs.size();
    double successRate =
        jobsTotal == 0 ? 0.0 : Math.round((completed * 1000.0) / jobsTotal) / 10.0;

    long pagesTotal = splits.stream().mapToLong(s -> Math.max(0, s.getPageCount())).sum();
    long recordsTotal = splits.stream().mapToLong(s -> Math.max(0, s.getRecordCount())).sum();

    long splitsLast24h =
        splits.stream()
            .filter(s -> s.getCreatedAt() != null && !s.getCreatedAt().isBefore(since))
            .count();
    long jobsLast24h =
        jobs.stream()
            .filter(j -> j.getStartedAt() != null && !j.getStartedAt().isBefore(since))
            .count();

    var configs = reportConfigRepository.findAll();
    long configsEnabled = configs.stream().filter(c -> c.isEnabled()).count();

    Map<String, Long> byFormat = new LinkedHashMap<>();
    Map<String, Long> byReport = new LinkedHashMap<>();
    for (SplitFileEntity s : splits) {
      String format =
          FormatLabels.inferFromPaths(
              s.getSourceFormat(), s.getStoragePath(), s.getGcsPath(), s.getSourceFileName());
      byFormat.merge(format.toLowerCase(Locale.ROOT), 1L, Long::sum);
      String report = s.getReportId() == null ? "unknown" : s.getReportId();
      byReport.merge(report, 1L, Long::sum);
    }

    List<NamedCount> splitsByFormat =
        byFormat.entrySet().stream()
            .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
            .map(e -> new NamedCount(e.getKey(), e.getValue()))
            .toList();

    List<NamedCount> splitsByReport =
        byReport.entrySet().stream()
            .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
            .limit(8)
            .map(e -> new NamedCount(e.getKey(), e.getValue()))
            .toList();

    List<JobSummary> recentJobs =
        jobs.stream()
            .sorted(
                Comparator.comparing(
                        IngestJobEntity::getStartedAt,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                    .reversed())
            .limit(10)
            .map(
                j ->
                    new JobSummary(
                        j.getId(),
                        j.getReportId(),
                        j.getSourceFileName(),
                        j.getStatus() == null ? "" : j.getStatus().name(),
                        j.getSplitCount(),
                        j.getMessage(),
                        j.getStartedAt(),
                        j.getFinishedAt()))
            .toList();

    return new DashboardStats(
        jobsTotal,
        completed,
        failed,
        running,
        successRate,
        splits.size(),
        pagesTotal,
        recordsTotal,
        configs.size(),
        configsEnabled,
        splitsLast24h,
        jobsLast24h,
        splitsByFormat,
        splitsByReport,
        recentJobs);
  }
}
