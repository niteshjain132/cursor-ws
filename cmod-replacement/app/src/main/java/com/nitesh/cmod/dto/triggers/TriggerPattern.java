package com.nitesh.cmod.dto.triggers;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Regex trigger for a line-oriented report field (header, date, page, data row, …). */
@JsonIgnoreProperties(ignoreUnknown = true)
public class TriggerPattern {

  /** Java regex. May include named groups. */
  private String pattern;

  /**
   * Capture group index used when extracting a single value (business date, page). Defaults to 1
   * when unset.
   */
  private Integer group;

  /** Optional date format override for the business-date trigger (e.g. {@code MM/dd/yyyy}). */
  private String dateFormat;

  public String getPattern() {
    return pattern;
  }

  public void setPattern(String pattern) {
    this.pattern = pattern;
  }

  public Integer getGroup() {
    return group;
  }

  public void setGroup(Integer group) {
    this.group = group;
  }

  public String getDateFormat() {
    return dateFormat;
  }

  public void setDateFormat(String dateFormat) {
    this.dateFormat = dateFormat;
  }
}
