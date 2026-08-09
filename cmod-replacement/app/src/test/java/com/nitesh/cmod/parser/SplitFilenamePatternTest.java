package com.nitesh.cmod.parser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class SplitFilenamePatternTest {

  @Test
  void rendersFlatFirmIdDatePattern() {
    String out =
        SplitFilenamePattern.render(
            "pos591.[firm_id].yyyyMMdd",
            "POS591",
            "CSV",
            "firm_id",
            "445",
            LocalDate.of(2026, 6, 5),
            1);
    assertEquals("pos591.445.20260605", out);
  }

  @Test
  void rendersDefaultWithReportIdToken() {
    String out =
        SplitFilenamePattern.render(
            SplitFilenamePattern.DEFAULT_CSV,
            "POS591",
            "CSV",
            "firm_id",
            "912",
            LocalDate.of(2026, 8, 9),
            1);
    assertEquals("pos591/2026/08/09/split/pos591.912.20260809", out);
  }

  @Test
  void rejectsUnknownBracketColumn() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            SplitFilenamePattern.render(
                "pos591.[account].yyyyMMdd.csv",
                "POS591",
                "CSV",
                "firm_id",
                "445",
                LocalDate.of(2026, 6, 5),
                1));
  }
}
