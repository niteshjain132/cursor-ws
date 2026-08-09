package com.nitesh.cmod.parser;

import com.nitesh.cmod.domain.ReportConfigEntity;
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

/** Compiles onboarded JSON config into patterns and runs a streaming split to a directory. */
public final class ReportSplitRunner {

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
    StreamingReportSplitter.CompiledConfig compiled = compile(config);
    List<SplitResult> results = new ArrayList<>();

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
                      "%s/%s/%s/%s/firm_%s/%s.txt",
                      firm.reportId, yyyy, mm, dd, firm.firmId, sub);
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

    try (Stream<String> lines = Files.lines(sourceFile, StandardCharsets.UTF_8)) {
      for (String line : (Iterable<String>) lines::iterator) {
        splitter.processLine(line);
      }
    }
    splitter.finish();
    return results;
  }
}
