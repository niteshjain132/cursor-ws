package com.nitesh.cmod.parser;

import java.time.LocalDate;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Renders CSV (and other) output relative paths from a simple token pattern. */
public final class SplitFilenamePattern {

  public static final String DEFAULT_CSV =
      "{reportId}/{format}/{yyyy}/{MM}/{dd}/{splitValue}/{seq}.csv";

  private static final Pattern UNSAFE = Pattern.compile("[^a-zA-Z0-9._-]+");

  private SplitFilenamePattern() {}

  public static String render(
      String pattern,
      String reportId,
      String format,
      String splitColumnName,
      String splitValue,
      LocalDate businessDate,
      int seq) {
    String template =
        pattern == null || pattern.isBlank() ? DEFAULT_CSV : pattern.trim();
    LocalDate date = businessDate == null ? LocalDate.now() : businessDate;
    String fmt =
        format == null || format.isBlank() ? "csv" : format.toLowerCase(Locale.ROOT);
    String value = sanitize(splitValue);
    String seqStr = String.format(Locale.ROOT, "%04d", Math.max(seq, 1));

    String out =
        template
            .replace("{reportId}", sanitize(reportId))
            .replace("{format}", sanitize(fmt))
            .replace("{splitColumn}", sanitize(splitColumnName))
            .replace("{splitColumnName}", sanitize(splitColumnName))
            .replace("{splitValue}", value)
            .replace("{firmId}", value)
            .replace("{yyyy}", String.format(Locale.ROOT, "%04d", date.getYear()))
            .replace("{MM}", String.format(Locale.ROOT, "%02d", date.getMonthValue()))
            .replace("{dd}", String.format(Locale.ROOT, "%02d", date.getDayOfMonth()))
            .replace("{seq}", seqStr);

    out = out.replace('\\', '/').replaceAll("/+", "/");
    if (out.startsWith("/")) {
      out = out.substring(1);
    }
    if (out.contains("..")) {
      throw new IllegalArgumentException(
          "outputSplitFilenamePattern must not contain '..': " + pattern);
    }
    if (out.isBlank()) {
      throw new IllegalArgumentException("outputSplitFilenamePattern resolved to empty path");
    }
    return out;
  }

  public static String sanitize(String raw) {
    if (raw == null || raw.isBlank()) {
      return "unknown";
    }
    String cleaned = UNSAFE.matcher(raw.trim()).replaceAll("_");
    cleaned = cleaned.replaceAll("^_+|_+$", "");
    return cleaned.isBlank() ? "unknown" : cleaned;
  }

  /** Quick structural check at onboard time (tokens optional). */
  public static void validate(String pattern) {
    if (pattern == null || pattern.isBlank()) {
      return;
    }
    String p = pattern.trim();
    if (p.contains("..")) {
      throw new IllegalArgumentException("outputSplitFilenamePattern must not contain '..'");
    }
    Matcher m = Pattern.compile("\\{([a-zA-Z]+)\\}").matcher(p);
    while (m.find()) {
      String token = m.group(1);
      switch (token) {
        case "reportId",
            "format",
            "splitColumn",
            "splitColumnName",
            "splitValue",
            "firmId",
            "yyyy",
            "MM",
            "dd",
            "seq" -> {
          /* ok */
        }
        default -> throw new IllegalArgumentException(
            "Unknown token {" + token + "} in outputSplitFilenamePattern");
      }
    }
  }
}
