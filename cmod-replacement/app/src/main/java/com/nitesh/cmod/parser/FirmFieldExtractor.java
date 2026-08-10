package com.nitesh.cmod.parser;

import java.util.Map;
import java.util.regex.Matcher;

/** Resolves firm/metadata fields from a regex match using dynamic group maps or named groups. */
public final class FirmFieldExtractor {

  private FirmFieldExtractor() {}

  public static String extract(Matcher matcher, String fieldName, Map<String, Object> fields) {
    if (fieldName == null || fieldName.isBlank()) {
      return "";
    }
    if (fields != null && fields.containsKey(fieldName)) {
      Object ref = fields.get(fieldName);
      String fromRef = fromFieldRef(matcher, ref);
      if (fromRef != null) {
        return fromRef;
      }
    }
    return namedGroupOrEmpty(matcher, fieldName);
  }

  public static String splitKey(
      Matcher matcher, String splitOn, Map<String, Object> fields) {
    String keyField = splitOn == null || splitOn.isBlank() ? "firmId" : splitOn.trim();
    String value = extract(matcher, keyField, fields);
    if (!value.isBlank()) {
      return value;
    }
    // Fallbacks for legacy POS591-style group order when splitOn is firmId.
    if ("firmId".equals(keyField) && matcher.groupCount() >= 2) {
      String g2 = matcher.group(2);
      return g2 == null ? "" : g2.trim();
    }
    return value;
  }

  private static String fromFieldRef(Matcher matcher, Object ref) {
    if (ref == null) {
      return null;
    }
    if (ref instanceof Number number) {
      int group = number.intValue();
      if (group < 0 || group > matcher.groupCount()) {
        return "";
      }
      String v = matcher.group(group);
      return v == null ? "" : v.trim();
    }
    String name = String.valueOf(ref).trim();
    if (name.isEmpty()) {
      return null;
    }
    // Numeric string → treat as group index
    if (name.chars().allMatch(Character::isDigit)) {
      int group = Integer.parseInt(name);
      if (group < 0 || group > matcher.groupCount()) {
        return "";
      }
      String v = matcher.group(group);
      return v == null ? "" : v.trim();
    }
    return namedGroupOrEmpty(matcher, name);
  }

  private static String namedGroupOrEmpty(Matcher matcher, String name) {
    try {
      String v = matcher.group(name);
      return v == null ? "" : v.trim();
    } catch (IllegalArgumentException | IllegalStateException e) {
      return "";
    }
  }
}
