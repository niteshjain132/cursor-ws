package com.nitesh.cmod.parser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nitesh.cmod.domain.ReportConfigEntity;
import com.nitesh.cmod.domain.ReportConfigId;
import com.nitesh.cmod.dto.ReportConfigRequest;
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

class Fcm001TriggersSplitterTest {

  private static final ObjectMapper MAPPER = new ObjectMapper();

  @TempDir Path tempDir;

  @Test
  void splitsFcm001TextUsingDynamicTriggers() throws Exception {
    Path sample = findSample("fcm001_multi_firm.txt");
    ReportConfigEntity config = fcm001FromSampleJson("TEXT");
    List<SplitResult> splits =
        TestSplitters.runner()
            .splitToDirectory(config, sample, tempDir.resolve("splits-txt"), null, null);

    assertEquals(2, splits.size());
    assertEquals("001", splits.get(0).getFirmId());
    assertEquals("ACME CLEARING SERVICES", splits.get(0).getFirmName());
    assertEquals("CME", splits.get(0).getExchange());
    assertEquals("CUST", splits.get(0).getProfile());
    assertEquals("2026-08-10", splits.get(0).getBusinessDate().toString());
    assertEquals(2, splits.get(0).getPageCount());
    assertEquals(3, splits.get(0).getRecordCount());

    assertEquals("445", splits.get(1).getFirmId());
    assertEquals("CANTOR FITZGERALD", splits.get(1).getFirmName());
    assertEquals(1, splits.get(1).getPageCount());
    assertEquals(2, splits.get(1).getRecordCount());

    String firm001 = Files.readString(tempDir.resolve("splits-txt").resolve(splits.get(0).getRelativePath()));
    assertTrue(firm001.contains("MEMBER FIRM 001"));
    assertTrue(!firm001.contains("MEMBER FIRM 445"));
  }

  @Test
  void splitsFcm001PdfUsingTriggersAndNamedGroups() throws Exception {
    Path pdf = tempDir.resolve("FCM001.CME.20260810.ready.pdf");
    writePdfFromText(pdf, Files.readString(findSample("fcm001_multi_firm.txt")));
    ReportConfigEntity config = fcm001FromSampleJson("PDF");
    // Region path is optional; clear region so full-text extract still exercises triggers.
    config.setRawJson(
        config
            .getRawJson()
            .replace("\"pdfRegion\"", "\"_pdfRegionUnused\"")
            .replace("\"pdfRegions\"", "\"_pdfRegionsUnused\""));

    List<SplitResult> splits =
        TestSplitters.runner()
            .splitToDirectory(
                config,
                pdf,
                tempDir.resolve("splits-pdf"),
                "FCM001.CME.20260810.ready.pdf",
                "application/pdf");

    assertEquals(2, splits.size());
    assertEquals("PDF", splits.get(0).getSourceFormat());
    assertEquals("001", splits.get(0).getFirmId());
    assertEquals("445", splits.get(1).getFirmId());
  }

  @Test
  void legacyFlatPatternsStillCompileWithDefaultFieldMap() {
    ReportConfigEntity config = new ReportConfigEntity();
    config.setId(new ReportConfigId("POS591", "TEXT"));
    config.setHeaderPattern("POS591");
    config.setBusinessDatePattern("BUSINESS\\s+DATE:\\s*(\\d{2}/\\d{2}/\\d{4})");
    config.setPagePattern("PAGE:\\s*(\\d+)");
    config.setFirmMetadataPattern(
        "Exch:\\s*(\\S+)\\s+Firm:\\s*(\\d+)\\s+(.+?)\\s+Origin:\\s*\\S+\\s+Position\\s+ACC:\\s*.+?\\s+Profile:\\s*(\\S+)");
    config.setDateFormat("MM/dd/yyyy");

    StreamingReportSplitter.CompiledConfig compiled = SplitTriggersCompiler.compile(config);
    assertEquals(2, compiled.firmFields().get("firmId"));
    assertEquals("firmId", compiled.splitOn());
  }

  private static ReportConfigEntity fcm001FromSampleJson(String format) throws Exception {
    Path json = findSample("fcm001_config_pdf.json");
    ReportConfigRequest request = MAPPER.readValue(Files.readString(json), ReportConfigRequest.class);
    request.setFormat(format);
    SplitTriggersCompiler.ResolvedPatterns resolved = SplitTriggersCompiler.resolve(request);
    ReportConfigEntity entity = new ReportConfigEntity();
    entity.setId(new ReportConfigId(request.getReportId(), format));
    SplitTriggersCompiler.applyResolvedToEntity(entity, resolved);
    entity.setInputFilenamePattern(request.getInputFilenamePattern());
    entity.setRawJson(MAPPER.writeValueAsString(request));
    return entity;
  }

  private static void writePdfFromText(Path pdf, String text) throws Exception {
    try (PDDocument doc = new PDDocument()) {
      PDType1Font font = new PDType1Font(Standard14Fonts.FontName.COURIER);
      PDPage page = new PDPage(PDRectangle.LETTER);
      doc.addPage(page);
      float y = 750;
      PDPageContentStream cs = new PDPageContentStream(doc, page);
      cs.setFont(font, 8);
      for (String line : text.split("\n")) {
        if (y < 40) {
          cs.close();
          page = new PDPage(PDRectangle.LETTER);
          doc.addPage(page);
          cs = new PDPageContentStream(doc, page);
          cs.setFont(font, 8);
          y = 750;
        }
        cs.beginText();
        cs.newLineAtOffset(30, y);
        cs.showText(line.length() > 110 ? line.substring(0, 110) : line);
        cs.endText();
        y -= 10;
      }
      cs.close();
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
}
