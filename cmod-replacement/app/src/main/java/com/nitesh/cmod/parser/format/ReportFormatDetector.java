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

  public static void assertAllowed(ReportFormat format, String supportedFormatsCsv) {
    if (supportedFormatsCsv == null || supportedFormatsCsv.isBlank()) {
      return; // default: all allowed
    }
    boolean ok =
        ArraysStream(supportedFormatsCsv)
            .anyMatch(s -> s.equalsIgnoreCase(format.name()));
    if (!ok) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Format "
              + format
              + " is not enabled for this report config. Allowed: "
              + supportedFormatsCsv);
    }
  }

  private static java.util.stream.Stream<String> ArraysStream(String csv) {
    return java.util.Arrays.stream(csv.split(","))
        .map(String::trim)
        .filter(s -> !s.isEmpty())
        .map(s -> s.toUpperCase(Locale.ROOT));
  }
}
