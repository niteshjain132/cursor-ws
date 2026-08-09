package com.nitesh.cmod.parser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ReadyFilenameParserTest {

  @Test
  void parsesDefaultReadyName() {
    var parsed =
        ReadyFilenameParser.parse(
            "NITE001.NASDAQ.20260809.ready", ReadyFilenameParser.DEFAULT_INPUT_PATTERN);
    assertEquals("NITE001", parsed.reportId());
    assertEquals("NASDAQ", parsed.exchange());
    assertEquals(LocalDate.of(2026, 8, 9), parsed.businessDate());
    assertEquals("ready", parsed.status());
    assertEquals("NITE001.NASDAQ.20260809.processing", parsed.withStatus("processing"));
  }

  @Test
  void parsesReadyCsvPattern() {
    String pattern = "{reportId}.{exchange}.{yyyyMMdd}.{status}.csv";
    var parsed = ReadyFilenameParser.parse("NITE001.test.20260809.ready.csv", pattern);
    assertEquals("NITE001", parsed.reportId());
    assertEquals("test", parsed.exchange());
    assertEquals(LocalDate.of(2026, 8, 9), parsed.businessDate());
    assertEquals("ready", parsed.status());
    assertEquals("NITE001.test.20260809.processing.csv", parsed.withStatus("processing"));
    assertEquals("NITE001.test.20260809.done.csv", parsed.withStatus("done"));
    assertEquals("NITE001.test.20260809.failed.csv", parsed.withStatus("failed"));
  }

  @Test
  void rejectsBadName() {
    assertThrows(
        IllegalArgumentException.class,
        () -> ReadyFilenameParser.parse("report.csv", ReadyFilenameParser.DEFAULT_INPUT_PATTERN));
  }

  @Test
  void matchesUsesConfiguredPattern() {
    String pattern = "{reportId}.{exchange}.{yyyyMMdd}.{status}.csv";
    assertTrue(ReadyFilenameParser.matches("foo/bar/NITE001.test.20260809.ready.csv", pattern));
    assertFalse(ReadyFilenameParser.matches("NITE001.NASDAQ.20260809.ready", pattern));
    assertTrue(
        ReadyFilenameParser.matches(
            "NITE001.NASDAQ.20260809.ready", ReadyFilenameParser.DEFAULT_INPUT_PATTERN));
  }

  @Test
  void validateRequiresCoreTokens() {
    assertThrows(
        IllegalArgumentException.class,
        () -> ReadyFilenameParser.validatePattern("{reportId}.{yyyyMMdd}"));
    ReadyFilenameParser.validatePattern("{reportId}.{exchange}.{yyyyMMdd}.{status}.csv");
  }

  @Test
  void acceptsLiteralReadyAsStatusSlot() {
    String pattern = "{reportId}.{exchange}.{yyyyMMdd}.ready";
    ReadyFilenameParser.validatePattern(pattern);
    assertEquals(
        "{reportId}.{exchange}.{yyyyMMdd}.{status}",
        ReadyFilenameParser.canonicalizePattern(pattern));

    var parsed = ReadyFilenameParser.parse("NITE001.NASDAQ.20260809.ready", pattern);
    assertEquals("ready", parsed.status());
    assertEquals("NITE001.NASDAQ.20260809.processing", parsed.withStatus("processing"));
    assertEquals("NITE001.NASDAQ.20260809.done", parsed.withStatus("done"));
    assertTrue(ReadyFilenameParser.matches("NITE001.NASDAQ.20260809.processing", pattern));
  }

  @Test
  void acceptsLiteralReadyWithCsvSuffix() {
    String pattern = "{reportId}.{exchange}.{yyyyMMdd}.ready.csv";
    ReadyFilenameParser.validatePattern(pattern);
    var parsed = ReadyFilenameParser.parse("NITE001.test.20260809.ready.csv", pattern);
    assertEquals("NITE001.test.20260809.processing.csv", parsed.withStatus("processing"));
  }
}
