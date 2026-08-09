package com.nitesh.cmod.api;

import com.nitesh.cmod.dto.ApiDtos.SplitContentPage;
import com.nitesh.cmod.dto.ApiDtos.SplitFileResponse;
import com.nitesh.cmod.service.SplitFileService;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.Resource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/splits")
public class SplitFileController {

  private final SplitFileService splitFileService;

  public SplitFileController(SplitFileService splitFileService) {
    this.splitFileService = splitFileService;
  }

  @GetMapping
  public List<SplitFileResponse> search(
      @RequestParam(required = false) String reportId,
      @RequestParam(required = false) String firmId,
      @RequestParam(required = false) String exchange,
      @RequestParam(required = false) String format,
      @RequestParam(required = false) String sourceFormat,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate businessDate) {
    String fmt = sourceFormat != null && !sourceFormat.isBlank() ? sourceFormat : format;
    return splitFileService.search(reportId, firmId, exchange, fmt, businessDate);
  }

  @GetMapping("/{id}")
  public SplitFileResponse get(@PathVariable String id) {
    return splitFileService.get(id);
  }

  @GetMapping("/{id}/gcs-uri")
  public Map<String, String> gcsUri(@PathVariable String id) {
    return Map.of("gcsPath", splitFileService.gcsUriFor(id));
  }

  @GetMapping("/{id}/download")
  public ResponseEntity<Resource> download(@PathVariable String id) {
    Resource resource = splitFileService.loadContent(id);
    String filename = splitFileService.downloadFileName(id);
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
        .header("X-GCS-URI", splitFileService.gcsUriFor(id))
        .contentType(splitFileService.mediaTypeFor(id))
        .body(resource);
  }

  @GetMapping("/{id}/preview")
  public ResponseEntity<Resource> preview(@PathVariable String id) {
    Resource resource = splitFileService.loadContent(id);
    return ResponseEntity.ok()
        .header("X-GCS-URI", splitFileService.gcsUriFor(id))
        .contentType(splitFileService.mediaTypeFor(id))
        .body(resource);
  }

  /** JSON content page for the Navigator preview modal (paginated when pageCount &gt; 20). */
  @GetMapping("/{id}/content")
  public SplitContentPage content(
      @PathVariable String id, @RequestParam(defaultValue = "1") int page) {
    return splitFileService.contentPage(id, page);
  }
}
