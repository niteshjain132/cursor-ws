package com.nitesh.cmod.parser.format;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Stream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.select.NodeVisitor;

/**
 * Converts PDF / HTML / TEXT inputs into a sequential UTF-8 line stream for the state-machine
 * splitter. CSV is handled separately by {@link com.nitesh.cmod.parser.CsvFirmSplitter}.
 */
public final class ReportLineExtractor {

  private ReportLineExtractor() {}

  public static Stream<String> lines(Path source, ReportFormat format) throws IOException {
    return switch (format) {
      case TEXT -> Files.lines(source, StandardCharsets.UTF_8);
      case HTML -> extractHtml(source).stream();
      case PDF -> extractPdf(source).stream();
      case CSV ->
          throw new IllegalArgumentException("CSV must be processed by CsvFirmSplitter, not line extractor");
    };
  }

  public static List<String> extractHtml(Path source) throws IOException {
    String html = Files.readString(source, StandardCharsets.UTF_8);
    Document doc = Jsoup.parse(html);
    // Prefer <pre>/<code> blocks when present (common for clearing dumps embedded in HTML).
    Element pre = doc.selectFirst("pre, code.report, .report-body, #report");
    if (pre != null) {
      return splitLines(pre.wholeText());
    }
    StringBuilder sb = new StringBuilder();
    doc.body()
        .traverse(
            new NodeVisitor() {
              @Override
              public void head(Node node, int depth) {
                if (node instanceof TextNode textNode) {
                  sb.append(textNode.getWholeText());
                } else if (node instanceof Element el) {
                  String tag = el.normalName();
                  if (tag.equals("br")
                      || tag.equals("p")
                      || tag.equals("div")
                      || tag.equals("tr")
                      || tag.equals("li")
                      || tag.equals("h1")
                      || tag.equals("h2")
                      || tag.equals("h3")) {
                    sb.append('\n');
                  }
                }
              }

              @Override
              public void tail(Node node, int depth) {
                if (node instanceof Element el) {
                  String tag = el.normalName();
                  if (tag.equals("p") || tag.equals("div") || tag.equals("tr") || tag.equals("li")) {
                    sb.append('\n');
                  }
                }
              }
            });
    return splitLines(sb.toString());
  }

  public static List<String> extractPdf(Path source) throws IOException {
    try (PDDocument document = Loader.loadPDF(source.toFile())) {
      PDFTextStripper stripper = new PDFTextStripper();
      stripper.setSortByPosition(true);
      String text = stripper.getText(document);
      return splitLines(text);
    }
  }

  public static List<String> readText(Path source) throws IOException {
    try (InputStream in = Files.newInputStream(source);
        Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8);
        BufferedReader br = new BufferedReader(reader)) {
      List<String> lines = new ArrayList<>();
      String line;
      while ((line = br.readLine()) != null) {
        lines.add(line);
      }
      return lines;
    }
  }

  private static List<String> splitLines(String text) {
    List<String> lines = new ArrayList<>();
    if (text == null || text.isEmpty()) {
      return lines;
    }
    String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
    Iterator<String> it = normalized.lines().iterator();
    while (it.hasNext()) {
      lines.add(it.next());
    }
    return lines;
  }
}
