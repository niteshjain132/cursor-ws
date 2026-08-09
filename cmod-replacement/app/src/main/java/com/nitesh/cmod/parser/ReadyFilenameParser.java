package com.nitesh.cmod.parser;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses extensionless landing names:
 *
 * <pre>
 *   {reportId}.{exchange}.{yyyyMMdd}.ready
 *   NITE001.NASDAQ.20260809.ready
 * </pre>
 */
public final class ReadyFilenameParser {

  public static final String READY = "ready";
  public static final String PROCESSING = "processing";
  public static final String DONE = "done";
  public static final String FAILED = "failed";

  private static final Pattern PATTERN =
      Pattern.compile(
          "^(?<report>[A-Za-z0-9_-]+)\\.(?<exchange>[A-Za-z0-9_-]+)\\.(?<date>\\d{8})\\.(?<status>ready|processing|done|failed)$",
          Pattern.CASE_INSENSITIVE);

  private static final DateTimeFormatter YMD = DateTimeFormatter.ofPattern("yyyyMMdd");

  private ReadyFilenameParser() {}

  public record ParsedReadyFile(
      String reportId, String exchange, LocalDate businessDate, String status, String leafName) {

    public String baseName() {
      return reportId
          + "."
          + exchange
          + "."
          + businessDate.format(YMD);
    }

    public String withStatus(String newStatus) {
      return baseName() + "." + newStatus.toLowerCase(Locale.ROOT);
    }
  }

  public static boolean isReadyStyle(String filename) {
    if (filename == null || filename.isBlank()) {
      return false;
    }
    String leaf = leaf(filename);
    return PATTERN.matcher(leaf).matches();
  }

  public static ParsedReadyFile parse(String filename) {
    if (filename == null || filename.isBlank()) {
      throw new IllegalArgumentException("filename is required");
    }
    String leaf = leaf(filename);
    Matcher m = PATTERN.matcher(leaf);
    if (!m.matches()) {
      throw new IllegalArgumentException(
          "Expected {reportId}.{exchange}.{yyyyMMdd}.ready (got '"
              + leaf
              + "'). Example: NITE001.NASDAQ.20260809.ready");
    }
    LocalDate date;
    try {
      date = LocalDate.parse(m.group("date"), YMD);
    } catch (DateTimeParseException e) {
      throw new IllegalArgumentException("Invalid yyyyMMdd date in filename: " + m.group("date"));
    }
    return new ParsedReadyFile(
        m.group("report"),
        m.group("exchange"),
        date,
        m.group("status").toLowerCase(Locale.ROOT),
        leaf);
  }

  private static String leaf(String filename) {
    String n = filename.trim().replace('\\', '/');
    int slash = n.lastIndexOf('/');
    return slash >= 0 ? n.substring(slash + 1) : n;
  }
}
