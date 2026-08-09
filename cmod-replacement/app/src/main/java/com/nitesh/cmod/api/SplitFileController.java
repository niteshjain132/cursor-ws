package com.nitesh.cmod.api;

import com.nitesh.cmod.dto.ApiDtos.SplitFileResponse;
import com.nitesh.cmod.service.SplitFileService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate businessDate) {
    return splitFileService.search(reportId, firmId, exchange, businessDate);
  }

  @GetMapping("/{id}")
  public SplitFileResponse get(@PathVariable String id) {
    return splitFileService.get(id);
  }

  @GetMapping("/{id}/download")
  public ResponseEntity<Resource> download(@PathVariable String id) {
    Resource resource = splitFileService.loadContent(id);
    String filename = splitFileService.downloadFileName(id);
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
        .contentType(MediaType.TEXT_PLAIN)
        .body(resource);
  }

  @GetMapping("/{id}/preview")
  public ResponseEntity<Resource> preview(@PathVariable String id) {
    Resource resource = splitFileService.loadContent(id);
    return ResponseEntity.ok().contentType(MediaType.TEXT_PLAIN).body(resource);
  }
}
