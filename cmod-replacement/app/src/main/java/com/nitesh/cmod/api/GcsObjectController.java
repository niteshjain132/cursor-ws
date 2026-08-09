package com.nitesh.cmod.api;

import com.nitesh.cmod.dto.GcsObjectRequest;
import com.nitesh.cmod.service.GcsObjectService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * External-friendly GCS helpers: compose {@code gs://} URIs from request body fields (no recursive
 * search) and download by that URI.
 */
@RestController
@RequestMapping("/api/gcs")
public class GcsObjectController {

  private final GcsObjectService gcsObjectService;

  public GcsObjectController(GcsObjectService gcsObjectService) {
    this.gcsObjectService = gcsObjectService;
  }

  @PostMapping("/resolve")
  public Map<String, Object> resolve(@Valid @RequestBody GcsObjectRequest request) {
    return gcsObjectService.resolve(request);
  }

  @PostMapping("/download")
  public ResponseEntity<Resource> download(@Valid @RequestBody GcsObjectRequest request) {
    Resource resource = gcsObjectService.download(request);
    String filename =
        resource.getFilename() == null ? request.getFilename() : resource.getFilename();
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
        .contentType(gcsObjectService.mediaTypeFor(request))
        .body(resource);
  }
}
