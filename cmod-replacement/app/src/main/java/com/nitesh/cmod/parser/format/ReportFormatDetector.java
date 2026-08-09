package com.nitesh.cmod.parser.format;

import java.util.Locale;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class ReportFormatDetector {

  private ReportFormatDetector() {}

  public static ReportFormat detect(String filename, String contentType) {
    Optional<ReportFormat> byName = ReportFormat.fromExtension(filename);
    if (byName.isPresent()) {
      return byName.get();
    }
    Optional<ReportFormat> byType = ReportFormat.fromContentType(contentType);
    if (byType.isPresent()) {
      return byType.get();
    }
    throw new ResponseStatusException(
        HttpStatus.BAD_REQUEST,
        "Unsupported report format for file '"
            + filename
            + "' (content-type="
            + contentType
            + "). Supported: TEXT/TXT, HTML, PDF, CSV");
  }

  public static void assertMatchesConfig(ReportFormat detected, String configuredFormat) {
    ReportFormat expected = ReportFormat.parse(configuredFormat);
    if (detected != expected) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "File format "
              + detected
              + " does not match config format "
              + expected
              + ". Each reportId+format pair must be onboarded separately.");
    }
  }
}
