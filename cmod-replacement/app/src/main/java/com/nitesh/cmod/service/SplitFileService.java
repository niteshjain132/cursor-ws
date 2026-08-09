package com.nitesh.cmod.service;

import com.nitesh.cmod.config.StorageProperties;
import com.nitesh.cmod.domain.SplitFileEntity;
import com.nitesh.cmod.dto.ApiDtos.SplitFileResponse;
import com.nitesh.cmod.repository.SplitFileRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SplitFileService {

  private final SplitFileRepository repository;
  private final StorageProperties storageProperties;

  public SplitFileService(SplitFileRepository repository, StorageProperties storageProperties) {
    this.repository = repository;
    this.storageProperties = storageProperties;
  }

  @Transactional(readOnly = true)
  public List<SplitFileResponse> search(
      String reportId, String firmId, String exchange, LocalDate businessDate) {
    return repository.search(emptyToNull(reportId), emptyToNull(firmId), emptyToNull(exchange), businessDate)
        .stream()
        .map(this::toResponse)
        .toList();
  }

  @Transactional(readOnly = true)
  public SplitFileResponse get(String id) {
    return toResponse(require(id));
  }

  @Transactional(readOnly = true)
  public Resource loadContent(String id) {
    SplitFileEntity entity = require(id);
    Path path = storageProperties.splitsPath().resolve(entity.getStoragePath());
    if (!Files.exists(path)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Split file missing on disk: " + id);
    }
    return new FileSystemResource(path);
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
    return entity.getReportId()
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
    return new SplitFileResponse(
        e.getId(),
        e.getReportId(),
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
