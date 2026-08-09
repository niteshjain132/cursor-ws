package com.nitesh.cmod.parser.format;

import java.util.Locale;

/** Normalize stored/display report formats to TEXT|HTML|PDF|CSV. */
public final class FormatLabels {

  private FormatLabels() {}

  public static String normalize(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    String v = raw.trim().toUpperCase(Locale.ROOT);
    return switch (v) {
      case "TEXT", "TXT", "PLAIN" -> "TEXT";
      case "HTML", "HTM" -> "HTML";
      case "PDF" -> "PDF";
      case "CSV" -> "CSV";
      default -> v;
    };
  }

  /** UI-facing lowercase label: text|html|pdf|csv */
  public static String display(String raw) {
    String n = normalize(raw);
    return n == null ? "" : n.toLowerCase(Locale.ROOT);
  }

  public static String inferFromPaths(String sourceFormat, String storagePath, String gcsPath, String sourceFileName) {
    String normalized = normalize(sourceFormat);
    if (normalized != null) {
      return normalized;
    }
    String fromPath = inferFromName(storagePath);
    if (fromPath != null) {
      return fromPath;
    }
    fromPath = inferFromName(gcsPath);
    if (fromPath != null) {
      return fromPath;
    }
    return inferFromName(sourceFileName);
  }

  private static String inferFromName(String name) {
    if (name == null || name.isBlank()) {
      return null;
    }
    String lower = name.toLowerCase(Locale.ROOT);
    // Path segment .../html/... or .../text/...
    if (lower.contains("/html/") || lower.contains("/htm/")) {
      return "HTML";
    }
    if (lower.contains("/pdf/")) {
      return "PDF";
    }
    if (lower.contains("/csv/")) {
      return "CSV";
    }
    if (lower.contains("/text/") || lower.contains("/txt/")) {
      return "TEXT";
    }
    int dot = lower.lastIndexOf('.');
    if (dot < 0) {
      return null;
    }
    String ext = lower.substring(dot + 1);
    return switch (ext) {
      case "txt", "text", "log", "dat" -> "TEXT";
      case "html", "htm" -> "HTML";
      case "pdf" -> "PDF";
      case "csv" -> "CSV";
      default -> null;
    };
  }
}
