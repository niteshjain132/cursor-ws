package com.nitesh.cmod.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class GcsPathBuilderTest {

  @Test
  void buildsLandingKey() {
    assertEquals(
        "nite001/2026/08/09/NITE001.NASDAQ.20260809.ready",
        GcsPathBuilder.landingObjectKey(
            "NITE001", LocalDate.of(2026, 8, 9), "NITE001.NASDAQ.20260809.ready"));
  }

  @Test
  void composesFromRequestBody() {
    assertEquals(
        "nite001/2026/08/09/NITE001.NASDAQ.20260809.done",
        GcsPathBuilder.composeObjectKey(
            "NITE001", LocalDate.of(2026, 8, 9), "NITE001.NASDAQ.20260809.done"));
  }

  @Test
  void buildsSplitKey() {
    assertEquals(
        "nite001/2026/08/09/split/nite001.222.20260809",
        GcsPathBuilder.splitObjectKey(
            "NITE001", LocalDate.of(2026, 8, 9), "nite001.222.20260809"));
  }

  @Test
  void composesSplitFilenameFromBody() {
    assertEquals(
        "nite001/2026/08/09/split/nite001.445.20260809",
        GcsPathBuilder.composeObjectKey(
            "NITE001", LocalDate.of(2026, 8, 9), "split/nite001.445.20260809"));
  }

  @Test
  void renamesStatusSuffix() {
    assertEquals(
        "nite001/2026/08/09/NITE001.NASDAQ.20260809.processing",
        GcsPathBuilder.withStatusSuffix(
            "nite001/2026/08/09/NITE001.NASDAQ.20260809.ready", "processing"));
  }
}
