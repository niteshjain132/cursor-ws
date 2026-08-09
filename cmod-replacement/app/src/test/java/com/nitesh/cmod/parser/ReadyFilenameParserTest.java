package com.nitesh.cmod.parser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ReadyFilenameParserTest {

  @Test
  void parsesReadyName() {
    var parsed = ReadyFilenameParser.parse("NITE001.NASDAQ.20260809.ready");
    assertEquals("NITE001", parsed.reportId());
    assertEquals("NASDAQ", parsed.exchange());
    assertEquals(LocalDate.of(2026, 8, 9), parsed.businessDate());
    assertEquals("ready", parsed.status());
    assertEquals("NITE001.NASDAQ.20260809.processing", parsed.withStatus("processing"));
  }

  @Test
  void rejectsBadName() {
    assertThrows(IllegalArgumentException.class, () -> ReadyFilenameParser.parse("report.csv"));
  }

  @Test
  void detectsReadyStyle() {
    assertTrue(ReadyFilenameParser.isReadyStyle("foo/bar/NITE001.NASDAQ.20260809.ready"));
  }
}
