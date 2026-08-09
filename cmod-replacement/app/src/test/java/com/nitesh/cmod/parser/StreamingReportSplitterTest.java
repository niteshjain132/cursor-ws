package com.nitesh.cmod.parser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.nitesh.cmod.domain.ReportConfigEntity;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StreamingReportSplitterTest {

  @TempDir Path tempDir;

  @Test
  void splitsMultiFirmSampleByFirmId() throws Exception {
    Path sample = findSample();
    ReportConfigEntity config = pos591Config();
    Path splitsRoot = tempDir.resolve("splits");
    List<SplitResult> splits =
        TestSplitters.runner().splitToDirectory(config, sample, splitsRoot, null, null);

    assertEquals(2, splits.size());
    assertEquals("445", splits.get(0).getFirmId());
    assertEquals("CANTOR FITZGERALD", splits.get(0).getFirmName());
    assertEquals("CME", splits.get(0).getExchange());
    assertEquals("ZPLUS", splits.get(0).getProfile());
    assertEquals("2026-06-05", splits.get(0).getBusinessDate().toString());
    assertEquals(2, splits.get(0).getPageCount());
    assertEquals("912", splits.get(1).getFirmId());
    assertEquals("EXAMPLE CAPITAL LLC", splits.get(1).getFirmName());
    assertEquals(1, splits.get(1).getPageCount());

    assertTrue(Files.exists(splitsRoot.resolve(splits.get(0).getRelativePath())));
    assertTrue(Files.exists(splitsRoot.resolve(splits.get(1).getRelativePath())));

    String firm445 = Files.readString(splitsRoot.resolve(splits.get(0).getRelativePath()));
    assertTrue(firm445.contains("Firm: 445"));
    assertTrue(firm445.contains("PAGE: 1"));
    assertTrue(firm445.contains("PAGE: 2"));
    assertTrue(!firm445.contains("Firm: 912"));
    assertTrue(!firm445.contains("PAGE: 3"));

    String firm912 = Files.readString(splitsRoot.resolve(splits.get(1).getRelativePath()));
    assertTrue(firm912.contains("Firm: 912"));
    assertTrue(firm912.contains("PAGE: 3"));
    assertTrue(!firm912.contains("Firm: 445"));
  }

  private static Path findSample() throws Exception {
    Path classpath = Path.of("src/test/resources/pos591_multi_firm.txt");
    if (Files.exists(classpath)) {
      return classpath.toAbsolutePath().normalize();
    }
    Path[] candidates =
        new Path[] {
          Path.of("../samples/pos591_multi_firm.txt"),
          Path.of("../../samples/pos591_multi_firm.txt"),
          Path.of("samples/pos591_multi_firm.txt")
        };
    for (Path p : candidates) {
      if (Files.exists(p)) {
        return p.toAbsolutePath().normalize();
      }
    }
    throw new IllegalStateException("Could not locate pos591_multi_firm.txt sample");
  }

  private static ReportConfigEntity pos591Config() {
    ReportConfigEntity config = new ReportConfigEntity();
    config.setId(new com.nitesh.cmod.domain.ReportConfigId("POS591", "TEXT"));
    config.setHeaderPattern("POS591");
    config.setBusinessDatePattern("BUSINESS\\s+DATE:\\s*(\\d{2}/\\d{2}/\\d{4})");
    config.setPagePattern("PAGE:\\s*(\\d+)");
    config.setFirmMetadataPattern(
        "Exch:\\s*(\\S+)\\s+Firm:\\s*(\\d+)\\s+(.+?)\\s+Origin:\\s*\\S+\\s+Position\\s+ACC:\\s*.+?\\s+Profile:\\s*(\\S+)");
    config.setDateFormat("MM/dd/yyyy");
    return config;
  }
}
