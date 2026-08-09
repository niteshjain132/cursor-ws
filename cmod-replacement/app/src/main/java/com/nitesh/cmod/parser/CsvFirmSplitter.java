package com.nitesh.cmod.parser;

import com.nitesh.cmod.domain.ReportConfigEntity;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;

/**
 * Splits a CSV by a single configured column ({@code splitColumnName}).
 *
 * <p>{@code outputSplitFilenamePattern} names the leaf file only. The GCS directory is always
 * {@code {reportId}/{yyyy}/{MM}/{dd}/split/} using the report's business date (from the landing
 * filename).
 */
public final class CsvFirmSplitter {

  private CsvFirmSplitter() {}

  public static List<SplitResult> split(
      ReportConfigEntity config, Path sourceFile, Path splitsRoot) throws Exception {
    return split(config, sourceFile, splitsRoot, LocalDate.now());
  }

  public static List<SplitResult> split(
      ReportConfigEntity config, Path sourceFile, Path splitsRoot, LocalDate businessDate)
      throws Exception {
    String splitColumn = config.getSplitColumnName();
    if (splitColumn == null || splitColumn.isBlank()) {
      throw new IllegalArgumentException(
          "CSV config requires splitColumnName (column used to split the file)");
    }
    String filenamePattern =
        config.getOutputSplitFilenamePattern() == null
                || config.getOutputSplitFilenamePattern().isBlank()
            ? SplitFilenamePattern.DEFAULT_CSV
            : config.getOutputSplitFilenamePattern();

    Map<String, SplitBucket> buckets = new LinkedHashMap<>();
    Map<String, Integer> subIds = new HashMap<>();
    LocalDate date = businessDate == null ? LocalDate.now() : businessDate;

    CSVFormat format =
        CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).setDelimiter(',').build();

    try (Reader reader = Files.newBufferedReader(sourceFile, StandardCharsets.UTF_8);
        CSVParser parser = new CSVParser(reader, format)) {

      List<String> headerNames = new ArrayList<>(parser.getHeaderNames());
      if (!headerNames.contains(splitColumn)) {
        throw new IllegalArgumentException(
            "CSV header missing splitColumnName '"
                + splitColumn
                + "'. Found: "
                + headerNames);
      }

      for (CSVRecord record : parser) {
        String splitValue = required(record, splitColumn);
        SplitBucket bucket = buckets.get(splitValue);
        if (bucket == null) {
          int subId = subIds.merge(splitValue, 1, Integer::sum);
          String leaf =
              SplitFilenamePattern.render(
                  filenamePattern,
                  config.getReportId(),
                  config.getFormat(),
                  splitColumn,
                  splitValue,
                  date,
                  subId);
          String relative =
              com.nitesh.cmod.storage.GcsPathBuilder.splitObjectKey(
                  config.getReportId(), date, leaf);
          Path out = splitsRoot.resolve(relative);
          Files.createDirectories(out.getParent());
          CSVPrinter printer =
              new CSVPrinter(
                  Files.newBufferedWriter(
                      out,
                      StandardCharsets.UTF_8,
                      StandardOpenOption.CREATE,
                      StandardOpenOption.TRUNCATE_EXISTING,
                      StandardOpenOption.WRITE),
                  CSVFormat.DEFAULT);
          if (!headerNames.isEmpty()) {
            printer.printRecord(headerNames);
          }
          bucket = new SplitBucket(splitValue, date, relative, printer, headerNames);
          buckets.put(splitValue, bucket);
        }

        List<String> values = new ArrayList<>(headerNames.size());
        for (String h : headerNames) {
          values.add(record.get(h));
        }
        bucket.printer.printRecord(values);
        bucket.recordCount++;
      }
    }

    List<SplitResult> results = new ArrayList<>();
    for (SplitBucket bucket : buckets.values()) {
      bucket.printer.flush();
      bucket.printer.close();
      results.add(
          SplitResult.builder()
              .reportId(config.getReportId())
              .sourceFormat(config.getFormat())
              .businessDate(bucket.businessDate)
              .exchange("")
              .firmId(bucket.splitValue)
              .firmName("")
              .profile("")
              .relativePath(bucket.relativePath)
              .pageCount(1)
              .recordCount(bucket.recordCount)
              .lines(List.of())
              .build());
    }
    return results;
  }

  private static String required(CSVRecord record, String column) {
    if (!record.isMapped(column)) {
      throw new IllegalArgumentException("Missing required CSV column: " + column);
    }
    String value = record.get(column);
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException("Blank value in split column: " + column);
    }
    return value.trim();
  }

  private static final class SplitBucket {
    final String splitValue;
    final LocalDate businessDate;
    final String relativePath;
    final CSVPrinter printer;
    final List<String> headerNames;
    int recordCount;

    SplitBucket(
        String splitValue,
        LocalDate businessDate,
        String relativePath,
        CSVPrinter printer,
        List<String> headerNames) {
      this.splitValue = splitValue;
      this.businessDate = businessDate;
      this.relativePath = relativePath;
      this.printer = printer;
      this.headerNames = headerNames;
    }
  }
}
