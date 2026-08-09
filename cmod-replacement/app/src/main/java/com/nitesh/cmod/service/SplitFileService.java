package com.nitesh.cmod.service;

import com.nitesh.cmod.domain.SplitFileEntity;
import com.nitesh.cmod.dto.ApiDtos.SplitFileResponse;
import com.nitesh.cmod.parser.format.FormatLabels;
import com.nitesh.cmod.repository.SplitFileRepository;
import com.nitesh.cmod.storage.ObjectStorage;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SplitFileService {

  private final SplitFileRepository repository;
  private final ObjectStorage objectStorage;

  public SplitFileService(SplitFileRepository repository, ObjectStorage objectStorage) {
    this.repository = repository;
    this.objectStorage = objectStorage;
  }

  @Transactional(readOnly = true)
  public List<SplitFileResponse> search(
      String reportId,
      String firmId,
      String exchange,
      String sourceFormat,
      LocalDate businessDate) {
    return repository
        .search(
            emptyToNull(reportId),
            emptyToNull(firmId),
            emptyToNull(exchange),
            emptyToNull(sourceFormat),
            businessDate)
        .stream()
        .map(this::toResponse)
        .toList();
  }

  @Transactional(readOnly = true)
  public SplitFileResponse get(String id) {
    return toResponse(require(id));
  }

  /**
   * Search returns DB metadata only. Download resolves the stored {@code gcsPath} via object
   * storage.
   *
   * <p>Content is buffered into a {@link ByteArrayResource} so Spring can safely measure length
   * without consuming a one-shot {@code InputStream} twice (which breaks {@code
   * InputStreamResource} downloads).
   */
  @Transactional(readOnly = true)
  public Resource loadContent(String id) {
    SplitFileEntity entity = require(id);
    String filename = downloadFileName(entity);
    try {
      if (!objectStorage.exists(entity.getGcsPath())) {
        throw new ResponseStatusException(
            HttpStatus.NOT_FOUND, "GCS object missing for " + entity.getGcsPath());
      }
      byte[] bytes;
      try (InputStream in = objectStorage.open(entity.getGcsPath())) {
        bytes = in.readAllBytes();
      }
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
          HttpStatus.INTERNAL_SERVER_ERROR,
          "Failed to open GCS object " + entity.getGcsPath() + ": " + e.getMessage(),
          e);
    }
  }

  @Transactional(readOnly = true)
  public String downloadFileName(String id) {
    return downloadFileName(require(id));
  }

  private static String downloadFileName(SplitFileEntity entity) {
    String storage = entity.getStoragePath() == null ? "" : entity.getStoragePath();
    String gcs = entity.getGcsPath() == null ? "" : entity.getGcsPath();
    String source = storage.isBlank() ? gcs : storage;
    String ext = "txt";
    int slash = Math.max(source.lastIndexOf('/'), source.lastIndexOf('\\'));
    String leaf = slash >= 0 ? source.substring(slash + 1) : source;
    int dot = leaf.lastIndexOf('.');
    if (dot >= 0 && dot < leaf.length() - 1) {
      ext = leaf.substring(dot + 1);
    } else if (entity.getSourceFormat() != null) {
      ext = entity.getSourceFormat().equalsIgnoreCase("CSV") ? "csv" : "txt";
    }
    String format =
        entity.getSourceFormat() == null
            ? "unk"
            : entity.getSourceFormat().toLowerCase(Locale.ROOT);
    return entity.getReportId()
        + "_"
        + format
        + "_firm_"
        + entity.getFirmId()
        + "_"
        + entity.getBusinessDate()
        + "."
        + ext;
  }

  @Transactional(readOnly = true)
  public MediaType mediaTypeFor(String id) {
    SplitFileEntity entity = require(id);
    String hint =
        ((entity.getStoragePath() == null ? "" : entity.getStoragePath())
                + " "
                + (entity.getGcsPath() == null ? "" : entity.getGcsPath())
                + " "
                + (entity.getSourceFormat() == null ? "" : entity.getSourceFormat()))
            .toLowerCase(Locale.ROOT);
    if (hint.contains(".csv") || hint.contains("csv")) {
      return MediaType.parseMediaType("text/csv");
    }
    if (hint.contains(".html") || hint.contains(".htm") || hint.contains("html")) {
      return MediaType.TEXT_HTML;
    }
    if (hint.contains(".pdf") || hint.contains("pdf")) {
      return MediaType.APPLICATION_PDF;
    }
    return MediaType.TEXT_PLAIN;
  }

  @Transactional(readOnly = true)
  public String gcsUriFor(String id) {
    return require(id).getGcsPath();
  }

  private SplitFileEntity require(String id) {
    return repository
        .findById(id)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Split file not found: " + id));
  }

  private static String emptyToNull(String value) {
    return value == null || value.isBlank() ? null : value.trim();
  }

  private SplitFileResponse toResponse(SplitFileEntity e) {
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
}
