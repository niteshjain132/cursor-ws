package com.nitesh.cmod.storage;

import java.time.LocalDate;
import java.util.Locale;

/**
 * Deterministic GCS object-key helpers.
 *
 * <p>Directory layout is always derived from reportId + date in the report filename (never from
 * {@code outputSplitFilenamePattern}):
 *
 * <pre>
 *   {reportIdLower}/{yyyy}/{MM}/{dd}/{REPORTID}.{EXCHANGE}.{yyyyMMdd}.ready
 *   {reportIdLower}/{yyyy}/{MM}/{dd}/split/{outputFileName}
 * </pre>
 *
 * <p>{@code outputSplitFilenamePattern} only supplies the leaf under {@code split/}.
 */
public final class GcsPathBuilder {

  private GcsPathBuilder() {}

  public static String reportFolder(String reportId) {
    return sanitize(reportId).toLowerCase(Locale.ROOT);
  }

  public static String dateFolder(LocalDate date) {
    return String.format(
        Locale.ROOT,
        "%04d/%02d/%02d",
        date.getYear(),
        date.getMonthValue(),
        date.getDayOfMonth());
  }

  /** Object key for a landing/source file under the report+date folder. */
  public static String landingObjectKey(String reportId, LocalDate businessDate, String leafName) {
    return reportFolder(reportId) + "/" + dateFolder(businessDate) + "/" + leafName.trim();
  }

  /**
   * Object key for a firm/split output. Directory comes from report date; {@code outputFileName} is
   * the leaf only (from {@code outputSplitFilenamePattern}).
   */
  public static String splitObjectKey(
      String reportId, LocalDate businessDate, String outputFileName) {
    String leaf = outputFileName == null ? "unknown" : outputFileName.trim().replace('\\', '/');
    int slash = leaf.lastIndexOf('/');
    if (slash >= 0) {
      leaf = leaf.substring(slash + 1);
    }
    if (leaf.isBlank()) {
      leaf = "unknown";
    }
    return reportFolder(reportId) + "/" + dateFolder(businessDate) + "/split/" + leaf;
  }

  public static String toGcsUri(String bucket, String objectKey) {
    return "gs://" + bucket + "/" + stripLeadingSlash(objectKey);
  }

  /**
   * Build object key from external API request fields — no listing/search required.
   *
   * @param filename leaf name, e.g. {@code NITE001.NASDAQ.20260809.ready} or a split leaf
   */
  public static String composeObjectKey(String reportId, LocalDate businessDate, String filename) {
    if (reportId == null || reportId.isBlank()) {
      throw new IllegalArgumentException("reportId is required");
    }
    if (businessDate == null) {
      throw new IllegalArgumentException("businessDate is required");
    }
    if (filename == null || filename.isBlank()) {
      throw new IllegalArgumentException("filename is required");
    }
    String leaf = filename.trim().replace('\\', '/');
    while (leaf.startsWith("/")) {
      leaf = leaf.substring(1);
    }
    // Callers may pass "split/..." for firm outputs under the date folder
    if (leaf.startsWith("split/")) {
      return reportFolder(reportId) + "/" + dateFolder(businessDate) + "/" + leaf;
    }
    int slash = leaf.lastIndexOf('/');
    if (slash >= 0) {
      leaf = leaf.substring(slash + 1);
    }
    return landingObjectKey(reportId, businessDate, leaf);
  }

  public static String withStatusSuffix(String objectKeyOrLeaf, String newSuffix) {
    String path = objectKeyOrLeaf;
    int slash = path.lastIndexOf('/');
    String dir = slash >= 0 ? path.substring(0, slash + 1) : "";
    String leaf = slash >= 0 ? path.substring(slash + 1) : path;
    String base = stripKnownStatus(leaf);
    String suffix = newSuffix.startsWith(".") ? newSuffix : "." + newSuffix;
    return dir + base + suffix;
  }

  public static String stripKnownStatus(String leaf) {
    String lower = leaf.toLowerCase(Locale.ROOT);
    for (String s : new String[] {".ready", ".processing", ".done", ".failed"}) {
      if (lower.endsWith(s)) {
        return leaf.substring(0, leaf.length() - s.length());
      }
    }
    return leaf;
  }

  private static String sanitize(String raw) {
    if (raw == null || raw.isBlank()) {
      return "unknown";
    }
    return raw.trim().replaceAll("[^a-zA-Z0-9._-]+", "_");
  }

  private static String stripLeadingSlash(String path) {
    if (path == null) {
      return "";
    }
    return path.startsWith("/") ? path.substring(1) : path;
  }
}
