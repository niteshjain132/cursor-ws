package com.nitesh.cmod.service;

import com.nitesh.cmod.dto.GcsObjectRequest;
import com.nitesh.cmod.storage.GcsPathBuilder;
import com.nitesh.cmod.storage.ObjectStorage;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Compose deterministic {@code gs://} URIs from request fields and stream objects — no recursive
 * search.
 */
@Service
public class GcsObjectService {

  private final ObjectStorage objectStorage;

  public GcsObjectService(ObjectStorage objectStorage) {
    this.objectStorage = objectStorage;
  }

  public Map<String, Object> resolve(GcsObjectRequest request) {
    String objectKey =
        GcsPathBuilder.composeObjectKey(
            request.getReportId(), request.getBusinessDate(), request.getFilename());
    String uri = objectStorage.toGcsUri(objectKey);
    boolean exists;
    try {
      exists = objectStorage.exists(uri);
    } catch (Exception e) {
      throw new ResponseStatusException(
          HttpStatus.INTERNAL_SERVER_ERROR, "Failed to check object: " + e.getMessage(), e);
    }
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("bucket", objectStorage.bucket());
    body.put("objectKey", objectKey);
    body.put("gcsPath", uri);
    body.put("exists", exists);
    return body;
  }

  public Resource download(GcsObjectRequest request) {
    Map<String, Object> resolved = resolve(request);
    String uri = (String) resolved.get("gcsPath");
    if (!Boolean.TRUE.equals(resolved.get("exists"))) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "GCS object not found: " + uri);
    }
    try (InputStream in = objectStorage.open(uri)) {
      byte[] bytes = in.readAllBytes();
      String leaf = request.getFilename().replace('\\', '/');
      int slash = leaf.lastIndexOf('/');
      String filename = slash >= 0 ? leaf.substring(slash + 1) : leaf;
      return new ByteArrayResource(bytes) {
        @Override
        public String getFilename() {
          return filename;
        }
      };
    } catch (ResponseStatusException e) {
      throw e;
    } catch (Exception e) {
      throw new ResponseStatusException(
          HttpStatus.INTERNAL_SERVER_ERROR, "Failed to download " + uri + ": " + e.getMessage(), e);
    }
  }

  public MediaType mediaTypeFor(GcsObjectRequest request) {
    String name = (request.getFilename() == null ? "" : request.getFilename()).toLowerCase(Locale.ROOT);
    if (name.endsWith(".csv") || name.contains("csv")) {
      return MediaType.parseMediaType("text/csv");
    }
    if (name.endsWith(".html") || name.endsWith(".htm")) {
      return MediaType.TEXT_HTML;
    }
    if (name.endsWith(".pdf")) {
      return MediaType.APPLICATION_PDF;
    }
    // Extensionless landing/split objects — default to text
    return MediaType.TEXT_PLAIN;
  }
}
