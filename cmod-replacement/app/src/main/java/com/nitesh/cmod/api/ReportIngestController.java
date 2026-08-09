package com.nitesh.cmod.api;

import com.nitesh.cmod.dto.ApiDtos.IngestJobResponse;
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

  public ReportIngestController(ReportIngestService reportIngestService) {
    this.reportIngestService = reportIngestService;
  }

  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public IngestJobResponse upload(
      @RequestParam("reportId") String reportId,
      @RequestParam("format") String format,
      @RequestPart("file") MultipartFile file) {
    return reportIngestService.ingest(reportId, format, file);
  }

  @GetMapping("/{jobId}")
  public IngestJobResponse getJob(@PathVariable String jobId) {
    return reportIngestService.getJob(jobId);
  }
}
