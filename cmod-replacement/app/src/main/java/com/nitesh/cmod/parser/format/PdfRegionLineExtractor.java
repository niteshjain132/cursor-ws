package com.nitesh.cmod.parser.format;

import com.nitesh.cmod.dto.triggers.PdfBBox;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.PDFTextStripperByArea;

/**
 * Extracts PDF text page-by-page. When a firm-header bbox is configured, region text is injected
 * immediately after the first header-like line on that page so the streaming splitter still sees
 * {@code header → firm} order.
 */
public final class PdfRegionLineExtractor {

  private PdfRegionLineExtractor() {}

  public static List<String> extract(Path source, PdfBBox firmRegion) throws IOException {
    return extract(source, firmRegion, null);
  }

  public static List<String> extract(Path source, PdfBBox firmRegion, Pattern headerPattern)
      throws IOException {
    try (PDDocument document = Loader.loadPDF(source.toFile())) {
      List<String> lines = new ArrayList<>();
      PDFTextStripper fullStripper = new PDFTextStripper();
      fullStripper.setSortByPosition(true);
      int pages = document.getNumberOfPages();
      for (int i = 1; i <= pages; i++) {
        fullStripper.setStartPage(i);
        fullStripper.setEndPage(i);
        List<String> pageLines = splitLines(fullStripper.getText(document));
        if (firmRegion != null && appliesToPage(firmRegion, i)) {
          String regionText = extractRegion(document, firmRegion, i);
          List<String> regionLines =
              splitLines(regionText).stream().filter(s -> !s.isBlank()).toList();
          if (!regionLines.isEmpty()) {
            pageLines = injectAfterHeader(pageLines, regionLines, headerPattern);
          }
        }
        lines.addAll(pageLines);
      }
      return lines;
    }
  }

  private static List<String> injectAfterHeader(
      List<String> pageLines, List<String> regionLines, Pattern headerPattern) {
    // Avoid duplicating region text already present in the page extract.
    boolean alreadyPresent =
        regionLines.stream()
            .allMatch(r -> pageLines.stream().anyMatch(p -> p.contains(r.trim()) || r.contains(p.trim())));
    if (alreadyPresent) {
      return pageLines;
    }
    List<String> out = new ArrayList<>(pageLines.size() + regionLines.size());
    int insertAt = 0;
    if (headerPattern != null) {
      for (int i = 0; i < pageLines.size(); i++) {
        if (headerPattern.matcher(pageLines.get(i)).find()) {
          insertAt = i + 1;
          break;
        }
      }
    }
    out.addAll(pageLines.subList(0, insertAt));
    out.addAll(regionLines);
    out.addAll(pageLines.subList(insertAt, pageLines.size()));
    return out;
  }

  private static boolean appliesToPage(PdfBBox region, int pageOneBased) {
    return region.getPage() == null || region.getPage() == pageOneBased;
  }

  private static String extractRegion(PDDocument document, PdfBBox bbox, int pageOneBased)
      throws IOException {
    PDPage page = document.getPage(pageOneBased - 1);
    PDFTextStripperByArea areaStripper = new PDFTextStripperByArea();
    areaStripper.setSortByPosition(true);
    java.awt.geom.Rectangle2D.Double rect =
        new java.awt.geom.Rectangle2D.Double(
            bbox.getX(), bbox.getY(), bbox.getWidth(), bbox.getHeight());
    areaStripper.addRegion("firm", rect);
    areaStripper.extractRegions(page);
    return areaStripper.getTextForRegion("firm");
  }

  private static List<String> splitLines(String text) {
    List<String> lines = new ArrayList<>();
    if (text == null || text.isEmpty()) {
      return lines;
    }
    String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
    normalized.lines().forEach(lines::add);
    return lines;
  }
}
