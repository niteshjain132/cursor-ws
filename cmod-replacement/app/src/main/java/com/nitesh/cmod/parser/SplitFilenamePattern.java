package com.nitesh.cmod.parser;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Renders the <em>leaf</em> output filename only (not a storage path).
 *
 * <p>Example: {@code nite001.[firm_id].yyyyMMdd} → {@code nite001.445.20260809}
 *
 * <p>GCS directory is built separately from the report filename date via {@code GcsPathBuilder}.
 */
public final class SplitFilenamePattern {

  /** Default leaf filename for CSV splits (extensionless). */
  public static final String DEFAULT_CSV = "{reportId}.[firm_id].yyyyMMdd";

  private static final Pattern UNSAFE = Pattern.compile("[^a-zA-Z0-9._-]+");
  private static final Pattern BRACKET = Pattern.compile("\\[([^\\]]+)\\]");
  private static final Pattern BRACE = Pattern.compile("\\{([a-zA-Z]+)\\}");

  private SplitFilenamePattern() {}

  /** Render leaf filename only — path separators are rejected. */
  public static String render(
      String pattern,
      String reportId,
      String format,
      String splitColumnName,
      String splitValue,
      LocalDate businessDate,
      int seq) {
    String template = pattern == null || pattern.isBlank() ? DEFAULT_CSV : pattern.trim();
    validate(template);

    LocalDate date = businessDate == null ? LocalDate.now() : businessDate;
    String fmt =
        format == null || format.isBlank() ? "csv" : format.toLowerCase(Locale.ROOT);
    String value = sanitize(splitValue);
    String seqStr = String.format(Locale.ROOT, "%04d", Math.max(seq, 1));
    String report = sanitize(reportId).toLowerCase(Locale.ROOT);

    String out = replaceBracketPlaceholders(template, splitColumnName, value);

    out =
        out.replace("{reportId}", report)
            .replace("{format}", sanitize(fmt))
            .replace("{splitColumn}", sanitize(splitColumnName))
            .replace("{splitColumnName}", sanitize(splitColumnName))
            .replace("{splitValue}", value)
            .replace("{firmId}", value)
            .replace("{seq}", seqStr)
            .replace("{yyyy}", String.format(Locale.ROOT, "%04d", date.getYear()))
            .replace("{MM}", String.format(Locale.ROOT, "%02d", date.getMonthValue()))
            .replace("{dd}", String.format(Locale.ROOT, "%02d", date.getDayOfMonth()));

    // Compact date tokens (longest first so yyyyMMdd is not partially rewritten)
    out = out.replace("yyyyMMdd", date.format(DateTimeFormatter.ofPattern("yyyyMMdd")));
    out = out.replace("yyyy-MM-dd", date.format(DateTimeFormatter.ISO_LOCAL_DATE));

    out = out.replace('\\', '/');
    int slash = out.lastIndexOf('/');
    if (slash >= 0) {
      out = out.substring(slash + 1);
    }
    if (out.isBlank()) {
      throw new IllegalArgumentException("outputSplitFilenamePattern resolved to empty filename");
    }
    return out;
  }

  private static String replaceBracketPlaceholders(
      String template, String splitColumnName, String splitValue) {
    Matcher m = BRACKET.matcher(template);
    StringBuilder sb = new StringBuilder();
    while (m.find()) {
      String name = m.group(1).trim();
      if (!isSplitPlaceholder(name, splitColumnName)) {
        throw new IllegalArgumentException(
            "Unknown column placeholder ["
                + name
                + "] in outputSplitFilenamePattern (expected ["
                + (splitColumnName == null ? "firm_id" : splitColumnName)
                + "])");
      }
      m.appendReplacement(sb, Matcher.quoteReplacement(splitValue));
    }
    m.appendTail(sb);
    return sb.toString();
  }

  private static boolean isSplitPlaceholder(String name, String splitColumnName) {
    if (name.equalsIgnoreCase("firm_id")
        || name.equalsIgnoreCase("firmId")
        || name.equalsIgnoreCase("splitValue")
        || name.equalsIgnoreCase("split_value")) {
      return true;
    }
    return splitColumnName != null && name.equalsIgnoreCase(splitColumnName.trim());
  }

  public static String sanitize(String raw) {
    if (raw == null || raw.isBlank()) {
      return "unknown";
    }
    String cleaned = UNSAFE.matcher(raw.trim()).replaceAll("_");
    cleaned = cleaned.replaceAll("^_+|_+$", "");
    return cleaned.isBlank() ? "unknown" : cleaned;
  }

  /**
   * Onboard-time check. Pattern is a <em>filename</em> only — do not put directory paths here; GCS
   * folders come from the report filename date.
   */
  public static void validate(String pattern) {
    if (pattern == null || pattern.isBlank()) {
      return;
    }
    String p = pattern.trim();
    if (p.contains("..")) {
      throw new IllegalArgumentException("outputSplitFilenamePattern must not contain '..'");
    }
    if (p.contains("/") || p.contains("\\")) {
      throw new IllegalArgumentException(
          "outputSplitFilenamePattern must be a filename only (no directories). "
              + "Storage path is derived from the date in the report filename.");
    }
    Matcher braces = BRACE.matcher(p);
    while (braces.find()) {
      String token = braces.group(1);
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
