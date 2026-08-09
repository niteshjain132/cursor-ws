package com.nitesh.cmod.parser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.nitesh.cmod.domain.ReportConfigEntity;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MultiFormatSplitterTest {

  @TempDir Path tempDir;

  @Test
  void splitsHtmlSampleByFirm() throws Exception {
    Path html = findSample("pos591_multi_firm.html");
    ReportConfigEntity config = pos591Config("HTML");
    List<SplitResult> splits =
        TestSplitters.runner()
            .splitToDirectory(
                config, html, tempDir.resolve("splits-html"), html.getFileName().toString(), "text/html");
    assertEquals(2, splits.size());
    assertEquals("HTML", splits.get(0).getSourceFormat());
    assertEquals("445", splits.get(0).getFirmId());
    assertEquals("912", splits.get(1).getFirmId());
  }

  @Test
  void splitsCsvSampleByFirmColumn() throws Exception {
    Path csv = findSample("pos591_multi_firm.csv");
    ReportConfigEntity config = pos591Config("CSV");
    config.setCsvMappingJson(
        "{\"hasHeader\":true,\"delimiter\":\",\",\"firmIdColumn\":\"firm_id\",\"firmNameColumn\":\"firm_name\",\"exchangeColumn\":\"exchange\",\"businessDateColumn\":\"business_date\",\"profileColumn\":\"profile\"}");
    List<SplitResult> splits =
        TestSplitters.runner()
            .splitToDirectory(
                config, csv, tempDir.resolve("splits-csv"), csv.getFileName().toString(), "text/csv");
    assertEquals(2, splits.size());
    assertEquals("CSV", splits.get(0).getSourceFormat());
    assertEquals("445", splits.get(0).getFirmId());
    assertEquals(3, splits.get(0).getRecordCount());
    assertEquals("912", splits.get(1).getFirmId());
    assertEquals(2, splits.get(1).getRecordCount());
    assertTrue(splits.get(0).getRelativePath().endsWith(".csv"));
  }

  @Test
  void splitsPdfExtractedTextByFirm() throws Exception {
    Path pdf = tempDir.resolve("pos591.pdf");
    writePdfFromText(pdf, Files.readString(findSample("pos591_multi_firm.txt")));
    ReportConfigEntity config = pos591Config("PDF");
    List<SplitResult> splits =
        TestSplitters.runner()
            .splitToDirectory(
                config, pdf, tempDir.resolve("splits-pdf"), "pos591.pdf", "application/pdf");
    assertEquals(2, splits.size());
    assertEquals("PDF", splits.get(0).getSourceFormat());
    assertEquals("445", splits.get(0).getFirmId());
    assertEquals("912", splits.get(1).getFirmId());
  }

  @Test
  void rejectsFormatMismatch() {
    Path txt = findSample("pos591_multi_firm.txt");
    ReportConfigEntity config = pos591Config("PDF");
    Exception ex =
        org.junit.jupiter.api.Assertions.assertThrows(
            Exception.class,
            () ->
                TestSplitters.runner()
                    .splitToDirectory(
                        config,
                        txt,
                        tempDir.resolve("splits-mismatch"),
                        "pos591.txt",
                        "text/plain"));
    assertTrue(ex.getMessage().toLowerCase().contains("format") || ex.getCause() != null);
  }

  private static void writePdfFromText(Path pdf, String text) throws Exception {
    try (PDDocument doc = new PDDocument()) {
      PDPage page = new PDPage(PDRectangle.LETTER);
      doc.addPage(page);
      PDType1Font font = new PDType1Font(Standard14Fonts.FontName.COURIER);
      float y = 750;
      try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
        cs.setFont(font, 8);
        for (String line : text.split("\n")) {
          if (y < 40) {
            break; // keep single page for fixture simplicity
          }
          cs.beginText();
          cs.newLineAtOffset(30, y);
          cs.showText(line.length() > 110 ? line.substring(0, 110) : line);
          cs.endText();
          y -= 10;
        }
      }
      doc.save(pdf.toFile());
    }
  }

  private static Path findSample(String name) {
    Path[] candidates =
        new Path[] {
          Path.of("src/test/resources/" + name),
          Path.of("../samples/" + name),
          Path.of("../../samples/" + name),
          Path.of("samples/" + name)
        };
    for (Path p : candidates) {
      if (Files.exists(p)) {
        return p.toAbsolutePath().normalize();
      }
    }
    throw new IllegalStateException("Missing sample: " + name);
  }

  private static ReportConfigEntity pos591Config(String format) {
    ReportConfigEntity config = new ReportConfigEntity();
    config.setId(new com.nitesh.cmod.domain.ReportConfigId("POS591", format));
    config.setHeaderPattern("POS591");
    config.setBusinessDatePattern("BUSINESS\\s+DATE:\\s*(\\d{2}/\\d{2}/\\d{4})");
    config.setPagePattern("PAGE:\\s*(\\d+)");
    config.setFirmMetadataPattern(
        "Exch:\\s*(\\S+)\\s+Firm:\\s*(\\d+)\\s+(.+?)\\s+Origin:\\s*\\S+\\s+Position\\s+ACC:\\s*.+?\\s+Profile:\\s*(\\S+)");
    config.setDateFormat("MM/dd/yyyy");
    return config;
  }
}
