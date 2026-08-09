package com.nitesh.cmod.service;

import com.nitesh.cmod.domain.IngestJobEntity;
import com.nitesh.cmod.domain.SplitFileEntity;
import com.nitesh.cmod.dto.ApiDtos.DashboardStats;
import com.nitesh.cmod.dto.ApiDtos.HourlyPoint;
import com.nitesh.cmod.dto.ApiDtos.JobSummary;
import com.nitesh.cmod.dto.ApiDtos.NamedCount;
import com.nitesh.cmod.dto.ApiDtos.SystemStatus;
import com.nitesh.cmod.parser.format.FormatLabels;
import com.nitesh.cmod.repository.IngestJobRepository;
import com.nitesh.cmod.repository.ReportConfigRepository;
import com.nitesh.cmod.repository.SplitFileRepository;
import com.nitesh.cmod.sidecar.PythonSidecarClient;
import com.nitesh.cmod.storage.ObjectStorage;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {

  private static final DateTimeFormatter HOUR_FMT =
      DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneOffset.UTC);

  private final IngestJobRepository ingestJobRepository;
  private final SplitFileRepository splitFileRepository;
  private final ReportConfigRepository reportConfigRepository;
  private final ObjectStorage objectStorage;
  private final PythonSidecarClient pythonSidecarClient;

  public DashboardService(
      IngestJobRepository ingestJobRepository,
      SplitFileRepository splitFileRepository,
      ReportConfigRepository reportConfigRepository,
      ObjectStorage objectStorage,
      PythonSidecarClient pythonSidecarClient) {
    this.ingestJobRepository = ingestJobRepository;
    this.splitFileRepository = splitFileRepository;
    this.reportConfigRepository = reportConfigRepository;
    this.objectStorage = objectStorage;
    this.pythonSidecarClient = pythonSidecarClient;
  }

  @Transactional(readOnly = true)
  public DashboardStats stats() {
    List<IngestJobEntity> jobs = ingestJobRepository.findAll();
    List<SplitFileEntity> splits = splitFileRepository.findAll();
    Instant now = Instant.now();
    Instant since = now.minus(24, ChronoUnit.HOURS);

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

    long bytesProcessedTotal =
        jobs.stream()
            .filter(j -> j.getStatus() == IngestJobEntity.Status.COMPLETED)
            .mapToLong(j -> j.getSourceBytes() == null ? 0L : j.getSourceBytes())
            .sum();

    long latencySamples = 0;
    long latencySum = 0;
    for (IngestJobEntity j : jobs) {
      Long ms = durationMs(j);
      if (ms != null && ms >= 0) {
        latencySum += ms;
        latencySamples++;
      }
    }
    long avgLatencyMs = latencySamples == 0 ? 0 : latencySum / latencySamples;

    var configs = reportConfigRepository.findAll();
    long configsEnabled = configs.stream().filter(c -> c.isEnabled()).count();

    Map<String, Long> byFormat = new LinkedHashMap<>();
    Map<String, Long> byReport = new LinkedHashMap<>();
    long javaEngine = 0;
    long sidecarEngine = 0;
    for (SplitFileEntity s : splits) {
      String format =
          FormatLabels.inferFromPaths(
              s.getSourceFormat(), s.getStoragePath(), s.getGcsPath(), s.getSourceFileName());
      String fmt = format.toLowerCase(Locale.ROOT);
      byFormat.merge(fmt, 1L, Long::sum);
      String report = s.getReportId() == null ? "unknown" : s.getReportId();
      byReport.merge(report, 1L, Long::sum);
      if ("pdf".equals(fmt) || "html".equals(fmt)) {
        sidecarEngine++;
      } else {
        javaEngine++;
      }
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

    List<NamedCount> engineMix =
        List.of(
            new NamedCount("CSV/TXT (Java)", javaEngine),
            new NamedCount("PDF/HTML (Sidecar)", sidecarEngine));

    List<HourlyPoint> volumeLast24h = buildHourlyVolume(jobs, since, now);

    List<JobSummary> recentJobs =
        jobs.stream()
            .sorted(
                Comparator.comparing(
                        IngestJobEntity::getStartedAt,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                    .reversed())
            .limit(10)
            .map(this::toSummary)
            .toList();

    List<JobSummary> recentFailures =
        jobs.stream()
            .filter(j -> j.getStatus() == IngestJobEntity.Status.FAILED)
            .sorted(
                Comparator.comparing(
                        IngestJobEntity::getFinishedAt,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                    .reversed())
            .limit(20)
            .map(this::toSummary)
            .toList();

    List<SystemStatus> systems = buildSystems(configsEnabled, configs.size());
    boolean operational =
        systems.stream().noneMatch(s -> "DOWN".equalsIgnoreCase(s.status()));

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
        bytesProcessedTotal,
        avgLatencyMs,
        operational,
        systems,
        splitsByFormat,
        splitsByReport,
        engineMix,
        volumeLast24h,
        recentJobs,
        recentFailures);
  }

  private List<SystemStatus> buildSystems(long configsEnabled, long configsTotal) {
    List<SystemStatus> systems = new ArrayList<>();
    boolean gcsOk;
    try {
      gcsOk = objectStorage != null;
    } catch (Exception e) {
      gcsOk = false;
    }
    systems.add(
        new SystemStatus(
            "GCS Bucket",
            gcsOk ? "UP" : "DOWN",
            gcsOk ? "Local emulator / object storage" : "Unavailable"));
    systems.add(
        new SystemStatus(
            "SQL Metadata",
            "UP",
            "H2 in-memory · " + configsEnabled + "/" + configsTotal + " configs enabled"));
    boolean sidecar = pythonSidecarClient != null && pythonSidecarClient.isEnabled();
    systems.add(
        new SystemStatus(
            "Python Sidecar",
            sidecar ? "UP" : "STANDBY",
            sidecar ? "HTML/PDF extract enabled" : "Disabled (Java fallback)"));
    systems.add(
        new SystemStatus(
            "Ingest API",
            "UP",
            "Virtual-thread split workers"));
    return systems;
  }

  private List<HourlyPoint> buildHourlyVolume(
      List<IngestJobEntity> jobs, Instant since, Instant now) {
    Map<Instant, long[]> buckets = new LinkedHashMap<>();
    Instant cursor = since.truncatedTo(ChronoUnit.HOURS);
    Instant end = now.truncatedTo(ChronoUnit.HOURS);
    while (!cursor.isAfter(end)) {
      buckets.put(cursor, new long[] {0L, 0L});
      cursor = cursor.plus(1, ChronoUnit.HOURS);
    }
    for (IngestJobEntity j : jobs) {
      if (j.getStartedAt() == null || j.getStartedAt().isBefore(since)) {
        continue;
      }
      Instant hour = j.getStartedAt().truncatedTo(ChronoUnit.HOURS);
      long[] slot = buckets.get(hour);
      if (slot == null) {
        continue;
      }
      slot[0] += 1;
      slot[1] += j.getSourceBytes() == null ? 0L : j.getSourceBytes();
    }
    List<HourlyPoint> out = new ArrayList<>(buckets.size());
    for (Map.Entry<Instant, long[]> e : buckets.entrySet()) {
      out.add(new HourlyPoint(HOUR_FMT.format(e.getKey()), e.getValue()[0], e.getValue()[1]));
    }
    return out;
  }

  private JobSummary toSummary(IngestJobEntity j) {
    return new JobSummary(
        j.getId(),
        j.getReportId(),
        j.getSourceFileName(),
        j.getStatus() == null ? "" : j.getStatus().name(),
        j.getSplitCount(),
        j.getMessage(),
        j.getStartedAt(),
        j.getFinishedAt(),
        j.getSourceBytes(),
        durationMs(j));
  }

  private static Long durationMs(IngestJobEntity j) {
    if (j.getStartedAt() == null || j.getFinishedAt() == null) {
      return null;
    }
    return ChronoUnit.MILLIS.between(j.getStartedAt(), j.getFinishedAt());
  }
}
