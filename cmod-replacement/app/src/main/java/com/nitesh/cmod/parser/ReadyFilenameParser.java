package com.nitesh.cmod.parser;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses landing filenames using a configurable token pattern from report config.
 *
 * <p>Default: {@code {reportId}.{exchange}.{yyyyMMdd}.{status}}
 *
 * <p>Also valid: {@code {reportId}.{exchange}.{yyyyMMdd}.{status}.csv}
 *
 * <p>Tokens: {@code {reportId}} {@code {exchange}} {@code {yyyyMMdd}} {@code {status}} ({@code
 * ready}|{@code processing}|{@code done}|{@code failed})
 */
public final class ReadyFilenameParser {

  public static final String READY = "ready";
  public static final String PROCESSING = "processing";
  public static final String DONE = "done";
  public static final String FAILED = "failed";

  public static final String DEFAULT_INPUT_PATTERN = "{reportId}.{exchange}.{yyyyMMdd}.{status}";

  private static final DateTimeFormatter YMD = DateTimeFormatter.ofPattern("yyyyMMdd");
  private static final Pattern TOKEN = Pattern.compile("\\{([a-zA-Z]+)\\}");

  private ReadyFilenameParser() {}

  public record ParsedReadyFile(
      String reportId,
      String exchange,
      LocalDate businessDate,
      String status,
      String leafName,
      String inputPattern) {

    public String withStatus(String newStatus) {
      return render(inputPattern, reportId, exchange, businessDate, newStatus);
    }
  }

  public static String normalizePattern(String pattern) {
    if (pattern == null || pattern.isBlank()) {
      return DEFAULT_INPUT_PATTERN;
    }
    return pattern.trim();
  }

  public static void validatePattern(String pattern) {
    String p = normalizePattern(pattern);
    if (p.contains("..") && !p.contains("{")) {
      // allow ".." only as part of nothing meaningful; reject path traversal
    }
    if (p.contains("/") || p.contains("\\")) {
      throw new IllegalArgumentException(
          "inputFilenamePattern must be a filename pattern only (no directories)");
    }
    if (!p.contains("{reportId}")) {
      throw new IllegalArgumentException("inputFilenamePattern must include {reportId}");
    }
    if (!p.contains("{yyyyMMdd}")) {
      throw new IllegalArgumentException("inputFilenamePattern must include {yyyyMMdd}");
    }
    if (!p.contains("{status}")) {
      throw new IllegalArgumentException(
          "inputFilenamePattern must include {status} (ready|processing|done|failed)");
    }
    Matcher m = TOKEN.matcher(p);
    while (m.find()) {
      switch (m.group(1)) {
        case "reportId", "exchange", "yyyyMMdd", "status" -> {
          /* ok */
        }
        default -> throw new IllegalArgumentException(
            "Unknown token {" + m.group(1) + "} in inputFilenamePattern");
      }
    }
    // Ensure pattern compiles
    toRegex(p);
  }

  public static boolean matches(String filename, String pattern) {
    try {
      parse(filename, pattern);
      return true;
    } catch (IllegalArgumentException e) {
      return false;
    }
  }

  public static ParsedReadyFile parse(String filename, String pattern) {
    if (filename == null || filename.isBlank()) {
      throw new IllegalArgumentException("filename is required");
    }
    String leaf = leaf(filename);
    String normalized = normalizePattern(pattern);
    Pattern regex = toRegex(normalized);
    Matcher m = regex.matcher(leaf);
    if (!m.matches()) {
      throw new IllegalArgumentException(
          "Filename '"
              + leaf
              + "' does not match inputFilenamePattern '"
              + normalized
              + "'. Example: "
              + example(normalized));
    }
    String reportId = m.group("reportId");
    String exchange = groupOrEmpty(m, "exchange");
    String status = m.group("status").toLowerCase(Locale.ROOT);
    LocalDate date;
    try {
      date = LocalDate.parse(m.group("yyyyMMdd"), YMD);
    } catch (DateTimeParseException e) {
      throw new IllegalArgumentException("Invalid yyyyMMdd date in filename: " + m.group("yyyyMMdd"));
    }
    return new ParsedReadyFile(reportId, exchange, date, status, leaf, normalized);
  }

  /** Rebuild leaf name for a status transition while preserving pattern literals (e.g. .csv). */
  public static String render(
      String pattern, String reportId, String exchange, LocalDate businessDate, String status) {
    String p = normalizePattern(pattern);
    String out = p;
    out = out.replace("{reportId}", reportId == null ? "" : reportId);
    out = out.replace("{exchange}", exchange == null ? "" : exchange);
    out =
        out.replace(
            "{yyyyMMdd}",
            businessDate == null ? "" : businessDate.format(YMD));
    out = out.replace("{status}", status == null ? READY : status.toLowerCase(Locale.ROOT));
    return out;
  }

  public static String example(String pattern) {
    return render(
        pattern, "NITE001", "NASDAQ", LocalDate.of(2026, 8, 9), READY);
  }

  private static Pattern toRegex(String pattern) {
    StringBuilder sb = new StringBuilder("^");
    Matcher m = TOKEN.matcher(pattern);
    int last = 0;
    List<String> seen = new ArrayList<>();
    while (m.find()) {
      sb.append(Pattern.quote(pattern.substring(last, m.start())));
      String token = m.group(1);
      if (seen.contains(token)) {
        throw new IllegalArgumentException("Duplicate token {" + token + "} in inputFilenamePattern");
      }
      seen.add(token);
      switch (token) {
        case "reportId" -> sb.append("(?<reportId>[A-Za-z0-9_-]+)");
        case "exchange" -> sb.append("(?<exchange>[A-Za-z0-9_-]+)");
        case "yyyyMMdd" -> sb.append("(?<yyyyMMdd>\\d{8})");
        case "status" -> sb.append("(?<status>ready|processing|done|failed)");
        default -> throw new IllegalArgumentException("Unknown token {" + token + "}");
      }
      last = m.end();
    }
    sb.append(Pattern.quote(pattern.substring(last)));
    sb.append("$");
    return Pattern.compile(sb.toString(), Pattern.CASE_INSENSITIVE);
  }

  private static String groupOrEmpty(Matcher m, String name) {
    try {
      String v = m.group(name);
      return v == null ? "" : v;
    } catch (IllegalArgumentException e) {
      return "";
    }
  }

  public static String leaf(String filename) {
    String n = filename.trim().replace('\\', '/');
    int slash = n.lastIndexOf('/');
    return slash >= 0 ? n.substring(slash + 1) : n;
  }
}
