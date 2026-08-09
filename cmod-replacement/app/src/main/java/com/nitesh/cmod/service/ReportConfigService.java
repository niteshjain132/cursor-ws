package com.nitesh.cmod.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nitesh.cmod.domain.ReportConfigEntity;
import com.nitesh.cmod.domain.ReportConfigId;
import com.nitesh.cmod.dto.ApiDtos.ReportConfigResponse;
import com.nitesh.cmod.dto.ReportConfigRequest;
import com.nitesh.cmod.parser.ReadyFilenameParser;
import com.nitesh.cmod.parser.ReportSplitRunner;
import com.nitesh.cmod.parser.SplitFilenamePattern;
import com.nitesh.cmod.parser.format.ReportFormat;
import com.nitesh.cmod.repository.ReportConfigRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReportConfigService {

  private final ReportConfigRepository repository;
  private final ObjectMapper objectMapper;
  private final ReportSplitRunner reportSplitRunner;

  public ReportConfigService(
      ReportConfigRepository repository,
      ObjectMapper objectMapper,
      ReportSplitRunner reportSplitRunner) {
    this.repository = repository;
    this.objectMapper = objectMapper;
    this.reportSplitRunner = reportSplitRunner;
  }

  @Transactional(readOnly = true)
  public java.util.List<ReportConfigResponse> list() {
    return repository.findAll().stream().map(this::toResponse).toList();
  }

  @Transactional(readOnly = true)
  public ReportConfigEntity requireEnabled(String reportId, String format) {
    ReportFormat parsed = parseFormat(format);
    ReportConfigEntity entity =
        repository
            .findByIdReportIdIgnoreCaseAndIdFormatIgnoreCase(reportId, parsed.name())
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Report config not found for reportId="
                            + reportId
                            + " format="
                            + parsed.name()
                            + ". Each format must be onboarded separately."));
    if (!entity.isEnabled()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Report config is disabled: " + reportId + " / " + parsed.name());
    }
    return entity;
  }

  public record LandingMatch(
      ReportConfigEntity config, ReadyFilenameParser.ParsedReadyFile parsed) {}

  /**
   * Resolve an enabled config whose {@code inputFilenamePattern} matches the landing filename.
   * Captured {@code reportId} must equal the config's reportId.
   */
  @Transactional(readOnly = true)
  public LandingMatch requireMatchingLandingFile(String filename) {
    String leaf = ReadyFilenameParser.leaf(filename);
    List<LandingMatch> matches = new ArrayList<>();
    for (ReportConfigEntity config : repository.findAll()) {
      if (!config.isEnabled()) {
        continue;
      }
      String pattern =
          ReadyFilenameParser.normalizePattern(config.getInputFilenamePattern());
      try {
        ReadyFilenameParser.ParsedReadyFile parsed = ReadyFilenameParser.parse(leaf, pattern);
        if (!config.getReportId().equalsIgnoreCase(parsed.reportId())) {
          continue;
        }
        matches.add(new LandingMatch(config, parsed));
      } catch (IllegalArgumentException ignored) {
        // pattern did not match
      }
    }
    if (matches.isEmpty()) {
      String configured =
          repository.findAll().stream()
              .filter(ReportConfigEntity::isEnabled)
              .map(
                  c ->
                      c.getReportId()
                          + "/"
                          + c.getFormat()
                          + " → "
                          + ReadyFilenameParser.normalizePattern(c.getInputFilenamePattern()))
              .sorted()
              .reduce((a, b) -> a + "; " + b)
              .orElse("(none)");
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "No enabled config inputFilenamePattern matches '"
              + leaf
              + "'. Enabled patterns: "
              + configured
              + ". Note: the name the server receives may include a hidden OS extension"
              + " (e.g. macOS 'Hide extension' can turn NITE001…ready into …ready.csv).");
    }
    if (matches.size() > 1) {
      String ids =
          matches.stream()
              .map(m -> m.config().getReportId() + "/" + m.config().getFormat())
              .sorted()
              .reduce((a, b) -> a + ", " + b)
              .orElse("");
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Ambiguous landing file '" + leaf + "' matched multiple configs: " + ids);
    }
    LandingMatch match = matches.get(0);
    if (!ReadyFilenameParser.READY.equals(match.parsed().status())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Landing file status must be .ready (got ." + match.parsed().status() + ")");
    }
    return match;
  }

  @Transactional(readOnly = true)
  public boolean matchesAnyLandingPattern(String filename) {
    if (filename == null || filename.isBlank()) {
      return false;
    }
    String leaf = ReadyFilenameParser.leaf(filename);
    for (ReportConfigEntity config : repository.findAll()) {
      if (!config.isEnabled()) {
        continue;
      }
      if (ReadyFilenameParser.matches(leaf, config.getInputFilenamePattern())) {
        return true;
      }
    }
    // Fallback: default pattern without needing a config row yet
    return ReadyFilenameParser.matches(leaf, ReadyFilenameParser.DEFAULT_INPUT_PATTERN);
  }

  @Transactional
  public ReportConfigResponse upsert(ReportConfigRequest request) {
    ReportFormat format = parseFormat(request.getFormat());
    validateForFormat(request, format);

    ReportConfigId id = new ReportConfigId(request.getReportId().trim(), format.name());
    ReportConfigEntity entity = repository.findById(id).orElseGet(ReportConfigEntity::new);
    entity.setId(id);
    entity.setName(
        request.getName() == null || request.getName().isBlank()
            ? request.getReportId() + " (" + format.name() + ")"
            : request.getName().trim());
    entity.setDescription(request.getDescription());
    entity.setEnabled(request.isEnabled());
    entity.setUpdatedAt(Instant.now());

    String inputPattern =
        ReadyFilenameParser.normalizePattern(request.getInputFilenamePattern());
    entity.setInputFilenamePattern(inputPattern);
    request.setInputFilenamePattern(inputPattern);

    if (format == ReportFormat.CSV) {
      entity.setHeaderPattern(null);
      entity.setBusinessDatePattern(null);
      entity.setPagePattern(null);
      entity.setFirmMetadataPattern(null);
      entity.setDateFormat(null);
      entity.setSplitColumnName(request.getSplitColumnName().trim());
      String pattern =
          request.getOutputSplitFilenamePattern() == null
                  || request.getOutputSplitFilenamePattern().isBlank()
              ? SplitFilenamePattern.DEFAULT_CSV
              : request.getOutputSplitFilenamePattern().trim();
      entity.setOutputSplitFilenamePattern(pattern);
      // Normalize request for stored raw JSON
      request.setHeaderPattern(null);
      request.setBusinessDatePattern(null);
      request.setPagePattern(null);
      request.setFirmMetadataPattern(null);
      request.setDateFormat(null);
      request.setOutputSplitFilenamePattern(pattern);
    } else {
      entity.setHeaderPattern(request.getHeaderPattern());
      entity.setBusinessDatePattern(request.getBusinessDatePattern());
      entity.setPagePattern(request.getPagePattern());
      entity.setFirmMetadataPattern(request.getFirmMetadataPattern());
      entity.setDateFormat(
          request.getDateFormat() == null || request.getDateFormat().isBlank()
              ? "MM/dd/yyyy"
              : request.getDateFormat());
      entity.setSplitColumnName(null);
      entity.setOutputSplitFilenamePattern(null);
      request.setSplitColumnName(null);
      request.setOutputSplitFilenamePattern(null);
    }

    try {
      request.setFormat(format.name());
      entity.setRawJson(objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(request));
    } catch (Exception e) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Unable to serialize config: " + e.getMessage());
    }

    if (format != ReportFormat.CSV) {
      reportSplitRunner.compile(entity);
    }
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
  public void delete(String reportId, String format) {
    ReportFormat parsed = parseFormat(format);
    ReportConfigId id = new ReportConfigId(reportId, parsed.name());
    if (!repository.existsById(id)) {
      throw new ResponseStatusException(
          HttpStatus.NOT_FOUND, "Report config not found: " + id);
    }
    repository.deleteById(id);
  }

  private void validateForFormat(ReportConfigRequest request, ReportFormat format) {
    try {
      ReadyFilenameParser.validatePattern(request.getInputFilenamePattern());
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    if (format == ReportFormat.CSV) {
      if (request.getSplitColumnName() == null || request.getSplitColumnName().isBlank()) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "CSV config requires splitColumnName (column used to split the file)");
      }
      try {
        SplitFilenamePattern.validate(request.getOutputSplitFilenamePattern());
      } catch (IllegalArgumentException e) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
      }
      return;
    }

    requirePattern(request.getHeaderPattern(), "headerPattern");
    requirePattern(request.getBusinessDatePattern(), "businessDatePattern");
    requirePattern(request.getPagePattern(), "pagePattern");
    requirePattern(request.getFirmMetadataPattern(), "firmMetadataPattern");
    try {
      java.util.regex.Pattern.compile(request.getHeaderPattern());
      java.util.regex.Pattern.compile(request.getBusinessDatePattern());
      java.util.regex.Pattern.compile(request.getPagePattern());
      java.util.regex.Pattern.compile(request.getFirmMetadataPattern());
    } catch (Exception e) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Invalid regex in config: " + e.getMessage());
    }
  }

  private static void requirePattern(String value, String field) {
    if (value == null || value.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, field + " is required for TEXT/HTML/PDF configs");
    }
  }

  private ReportFormat parseFormat(String format) {
    if (format == null || format.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "format is required and must be exactly one of: TEXT, HTML, PDF, CSV");
    }
    try {
      return ReportFormat.parse(format.trim().toUpperCase(Locale.ROOT));
    } catch (Exception e) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Unknown format: " + format + ". Use TEXT, HTML, PDF, or CSV");
    }
  }

  private ReportConfigResponse toResponse(ReportConfigEntity e) {
    return new ReportConfigResponse(
        e.getReportId(),
        e.getFormat(),
        e.getName(),
        e.getDescription(),
        e.getHeaderPattern(),
        e.getBusinessDatePattern(),
        e.getPagePattern(),
        e.getFirmMetadataPattern(),
        e.getDateFormat(),
        e.getSplitColumnName(),
        e.getOutputSplitFilenamePattern(),
        ReadyFilenameParser.normalizePattern(e.getInputFilenamePattern()),
        e.isEnabled(),
        e.getCreatedAt(),
        e.getUpdatedAt());
  }
}
