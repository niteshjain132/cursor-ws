package com.nitesh.cmod.parser;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nitesh.cmod.domain.ReportConfigEntity;
import com.nitesh.cmod.dto.CsvMapping;
import com.nitesh.cmod.parser.format.ReportFormat;
import com.nitesh.cmod.parser.format.ReportFormatDetector;
import com.nitesh.cmod.parser.format.ReportLineExtractor;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Compiles onboarded JSON config and runs format-aware streaming splits. */
public final class ReportSplitRunner {

  private static final ObjectMapper MAPPER = new ObjectMapper();

  private ReportSplitRunner() {}

  public static StreamingReportSplitter.CompiledConfig compile(ReportConfigEntity config) {
    DateTimeFormatter formatter =
        DateTimeFormatter.ofPattern(config.getDateFormat(), Locale.US);
    return new StreamingReportSplitter.CompiledConfig(
        config.getReportId(),
        Pattern.compile(config.getHeaderPattern()),
        Pattern.compile(config.getBusinessDatePattern()),
        Pattern.compile(config.getPagePattern()),
        Pattern.compile(config.getFirmMetadataPattern()),
        formatter);
  }

  public static List<SplitResult> splitToDirectory(
      ReportConfigEntity config, Path sourceFile, Path splitsRoot) throws Exception {
    return splitToDirectory(config, sourceFile, splitsRoot, null, null);
  }

  public static List<SplitResult> splitToDirectory(
      ReportConfigEntity config,
      Path sourceFile,
      Path splitsRoot,
      String originalFilename,
      String contentType)
      throws Exception {
    String name = originalFilename != null ? originalFilename : sourceFile.getFileName().toString();
    ReportFormat detected = ReportFormatDetector.detect(name, contentType);
    ReportFormat configured = ReportFormat.parse(config.getFormat());
    ReportFormatDetector.assertMatchesConfig(detected, configured.name());

    if (configured == ReportFormat.CSV) {
      CsvMapping mapping = resolveCsvMapping(config);
      return CsvFirmSplitter.split(config, mapping, sourceFile, splitsRoot);
    }

    return splitLineOriented(config, sourceFile, splitsRoot, configured);
  }

  private static List<SplitResult> splitLineOriented(
      ReportConfigEntity config, Path sourceFile, Path splitsRoot, ReportFormat format)
      throws Exception {
    StreamingReportSplitter.CompiledConfig compiled = compile(config);
    List<SplitResult> results = new ArrayList<>();
    String outExt = "txt";

    StreamingReportSplitter splitter =
        new StreamingReportSplitter(
            compiled,
            firm -> {
              String yyyy = firm.businessDate.getYear() + "";
              String mm = String.format("%02d", firm.businessDate.getMonthValue());
              String dd = String.format("%02d", firm.businessDate.getDayOfMonth());
              String sub = String.format("%04d", firm.subId);
              firm.relativePath =
                  String.format(
                      "%s/%s/%s/%s/firm_%s/%s.%s",
                      firm.reportId, yyyy, mm, dd, firm.firmId, sub, outExt);
            },
            () ->
                new StreamingReportSplitter.SplitSink() {
                  private StreamingReportSplitter.ActiveFirm firm;
                  private java.io.BufferedWriter writer;

                  @Override
                  public void open(StreamingReportSplitter.ActiveFirm firm) throws Exception {
                    this.firm = firm;
                    Path out = splitsRoot.resolve(firm.relativePath);
                    Files.createDirectories(out.getParent());
                    writer =
                        Files.newBufferedWriter(
                            out,
                            StandardCharsets.UTF_8,
                            StandardOpenOption.CREATE,
                            StandardOpenOption.TRUNCATE_EXISTING,
                            StandardOpenOption.WRITE);
                  }

                  @Override
                  public void writeLine(String line) throws Exception {
                    writer.write(line);
                    writer.newLine();
                  }

                  @Override
                  public SplitResult closeAndBuild() throws Exception {
                    writer.flush();
                    writer.close();
                    SplitResult result =
                        SplitResult.builder()
                            .reportId(firm.reportId)
                            .businessDate(firm.businessDate)
                            .exchange(firm.exchange)
                            .firmId(firm.firmId)
                            .firmName(firm.firmName)
                            .profile(firm.profile)
                            .relativePath(firm.relativePath)
                            .pageCount(Math.max(1, firm.pageCount))
                            .recordCount(firm.recordCount)
                            .lines(List.of())
                            .build();
                    results.add(result);
                    return result;
                  }

                  @Override
                  public void close() throws Exception {
                    if (writer != null) {
                      writer.close();
                    }
                  }
                });

    try (Stream<String> lines = ReportLineExtractor.lines(sourceFile, format)) {
      for (String line : (Iterable<String>) lines::iterator) {
        splitter.processLine(line);
      }
    }
    splitter.finish();
    return results;
  }

  public static CsvMapping resolveCsvMapping(ReportConfigEntity config) throws Exception {
    if (config.getCsvMappingJson() != null && !config.getCsvMappingJson().isBlank()) {
      return MAPPER.readValue(config.getCsvMappingJson(), CsvMapping.class);
    }
    // defaults
    return new CsvMapping();
  }
}
