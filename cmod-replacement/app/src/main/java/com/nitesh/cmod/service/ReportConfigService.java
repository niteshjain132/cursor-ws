package com.nitesh.cmod.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nitesh.cmod.domain.ReportConfigEntity;
import com.nitesh.cmod.dto.ApiDtos.ReportConfigResponse;
import com.nitesh.cmod.dto.ReportConfigRequest;
import com.nitesh.cmod.parser.ReportSplitRunner;
import com.nitesh.cmod.repository.ReportConfigRepository;
import java.time.Instant;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReportConfigService {

  private final ReportConfigRepository repository;
  private final ObjectMapper objectMapper;

  public ReportConfigService(ReportConfigRepository repository, ObjectMapper objectMapper) {
    this.repository = repository;
    this.objectMapper = objectMapper;
  }

  @Transactional(readOnly = true)
  public List<ReportConfigResponse> list() {
    return repository.findAll().stream().map(this::toResponse).toList();
  }

  @Transactional(readOnly = true)
  public ReportConfigEntity requireEnabled(String reportId) {
    ReportConfigEntity entity =
        repository
            .findById(reportId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Report config not found: " + reportId));
    if (!entity.isEnabled()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Report config is disabled: " + reportId);
    }
    return entity;
  }

  @Transactional
  public ReportConfigResponse upsert(ReportConfigRequest request) {
    validatePatterns(request);
    ReportConfigEntity entity =
        repository.findById(request.getReportId()).orElseGet(ReportConfigEntity::new);
    entity.setReportId(request.getReportId().trim());
    entity.setName(
        request.getName() == null || request.getName().isBlank()
            ? request.getReportId()
            : request.getName().trim());
    entity.setDescription(request.getDescription());
    entity.setHeaderPattern(request.getHeaderPattern());
    entity.setBusinessDatePattern(request.getBusinessDatePattern());
    entity.setPagePattern(request.getPagePattern());
    entity.setFirmMetadataPattern(request.getFirmMetadataPattern());
    entity.setDateFormat(
        request.getDateFormat() == null || request.getDateFormat().isBlank()
            ? "MM/dd/yyyy"
            : request.getDateFormat());
    entity.setEnabled(request.isEnabled());
    entity.setUpdatedAt(Instant.now());
    try {
      entity.setRawJson(objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(request));
    } catch (Exception e) {
      entity.setRawJson("{}");
    }
    // compile once to fail fast
    ReportSplitRunner.compile(entity);
    return toResponse(repository.save(entity));
  }

  @Transactional
  public ReportConfigResponse upsertFromJson(String json) {
    try {
      ReportConfigRequest request = objectMapper.readValue(json, ReportConfigRequest.class);
      return upsert(request);
    } catch (ResponseStatusException e) {
      throw e;
    } catch (Exception e) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Invalid report config JSON: " + e.getMessage());
    }
  }

  @Transactional
  public void delete(String reportId) {
    if (!repository.existsById(reportId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Report config not found: " + reportId);
    }
    repository.deleteById(reportId);
  }

  private void validatePatterns(ReportConfigRequest request) {
    try {
      Pattern.compile(request.getHeaderPattern());
      Pattern.compile(request.getBusinessDatePattern());
      Pattern.compile(request.getPagePattern());
      Pattern.compile(request.getFirmMetadataPattern());
    } catch (Exception e) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Invalid regex in config: " + e.getMessage());
    }
  }

  private ReportConfigResponse toResponse(ReportConfigEntity e) {
    return new ReportConfigResponse(
        e.getReportId(),
        e.getName(),
        e.getDescription(),
        e.getHeaderPattern(),
        e.getBusinessDatePattern(),
        e.getPagePattern(),
        e.getFirmMetadataPattern(),
        e.getDateFormat(),
        e.isEnabled(),
        e.getCreatedAt(),
        e.getUpdatedAt());
  }
}
