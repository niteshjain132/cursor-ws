package com.nitesh.cmod.service;

import com.nitesh.cmod.domain.SplitFileEntity;
import com.nitesh.cmod.dto.ApiDtos.SplitFileResponse;
import com.nitesh.cmod.parser.format.FormatLabels;
import com.nitesh.cmod.repository.SplitFileRepository;
import com.nitesh.cmod.storage.ObjectStorage;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.List;
import org.springframework.core.io.InputStreamResource;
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
   */
  @Transactional(readOnly = true)
  public Resource loadContent(String id) {
    SplitFileEntity entity = require(id);
    try {
      if (!objectStorage.exists(entity.getGcsPath())) {
        throw new ResponseStatusException(
            HttpStatus.NOT_FOUND, "GCS object missing for " + entity.getGcsPath());
      }
      InputStream in = objectStorage.open(entity.getGcsPath());
      return new InputStreamResource(in) {
        @Override
        public String getFilename() {
          return downloadFileName(id);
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
    SplitFileEntity entity = require(id);
    String storage = entity.getStoragePath();
    String ext = "txt";
    int dot = storage.lastIndexOf('.');
    if (dot >= 0) {
      ext = storage.substring(dot + 1);
    }
    String format =
        entity.getSourceFormat() == null ? "UNK" : entity.getSourceFormat().toLowerCase();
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
    String storage = entity.getStoragePath().toLowerCase();
    if (storage.endsWith(".csv")) {
      return MediaType.parseMediaType("text/csv");
    }
    if (storage.endsWith(".html") || storage.endsWith(".htm")) {
      return MediaType.TEXT_HTML;
    }
    if (storage.endsWith(".pdf")) {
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
