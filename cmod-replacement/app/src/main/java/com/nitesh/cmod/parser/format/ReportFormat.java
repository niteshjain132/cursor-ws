package com.nitesh.cmod.parser.format;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public enum ReportFormat {
  TEXT,
  HTML,
  PDF,
  CSV;

  public static Optional<ReportFormat> fromExtension(String filename) {
    if (filename == null || filename.isBlank()) {
      return Optional.empty();
    }
    String lower = filename.toLowerCase(Locale.ROOT);
    int dot = lower.lastIndexOf('.');
    if (dot < 0) {
      return Optional.empty();
    }
    String ext = lower.substring(dot + 1);
    return switch (ext) {
      case "txt", "text", "log", "dat" -> Optional.of(TEXT);
      case "html", "htm" -> Optional.of(HTML);
      case "pdf" -> Optional.of(PDF);
      case "csv" -> Optional.of(CSV);
      default -> Optional.empty();
    };
  }

  public static Optional<ReportFormat> fromContentType(String contentType) {
    if (contentType == null || contentType.isBlank()) {
      return Optional.empty();
    }
    String ct = contentType.toLowerCase(Locale.ROOT);
    if (ct.contains("pdf")) {
      return Optional.of(PDF);
    }
    if (ct.contains("html")) {
      return Optional.of(HTML);
    }
    if (ct.contains("csv")) {
      return Optional.of(CSV);
    }
    if (ct.contains("text/plain") || ct.contains("text/")) {
      return Optional.of(TEXT);
    }
    return Optional.empty();
  }

  public static ReportFormat parse(String value) {
    return ReportFormat.valueOf(value.trim().toUpperCase(Locale.ROOT));
  }

  public static boolean isKnown(String value) {
    return Arrays.stream(values()).anyMatch(v -> v.name().equalsIgnoreCase(value.trim()));
  }
}
