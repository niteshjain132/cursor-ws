package com.nitesh.cmod.api;

import com.nitesh.cmod.dto.ApiDtos.IngestJobResponse;
import com.nitesh.cmod.service.ReportConfigService;
import com.nitesh.cmod.service.ReportIngestService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/ingest")
public class ReportIngestController {

  private final ReportIngestService reportIngestService;
  private final ReportConfigService reportConfigService;

  public ReportIngestController(
      ReportIngestService reportIngestService, ReportConfigService reportConfigService) {
    this.reportIngestService = reportIngestService;
    this.reportConfigService = reportConfigService;
  }

  /**
   * Preferred: upload a file matching the config {@code inputFilenamePattern} (e.g. {@code
   * NITE001.test.20260809.ready.csv}). reportId/date/status come from the pattern; format comes
   * from the matched config. File is stored under {@code
   * gs://bucket/{reportId}/{yyyy}/{mm}/{dd}/...} and claimed {@code ready → processing}.
   */
  @PostMapping(path = "/ready", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public IngestJobResponse uploadReady(@RequestPart("file") MultipartFile file) {
    return reportIngestService.ingestReady(file);
  }

  /** Legacy: explicit reportId + format. Also auto-routes landing-pattern filenames. */
  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public IngestJobResponse upload(
      @RequestParam(value = "reportId", required = false) String reportId,
      @RequestParam(value = "format", required = false) String format,
      @RequestPart("file") MultipartFile file) {
    String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
    if (reportConfigService.matchesAnyLandingPattern(name)
        || reportId == null
        || reportId.isBlank()) {
      return reportIngestService.ingestReady(file);
    }
    return reportIngestService.ingest(reportId, format, file);
  }

  @GetMapping("/{jobId}")
  public IngestJobResponse getJob(@PathVariable String jobId) {
    return reportIngestService.getJob(jobId);
  }
}
