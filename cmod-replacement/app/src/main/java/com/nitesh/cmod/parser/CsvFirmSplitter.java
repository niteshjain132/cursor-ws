package com.nitesh.cmod.parser;

import com.nitesh.cmod.domain.ReportConfigEntity;
import com.nitesh.cmod.dto.CsvMapping;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;

/** Splits CSV reports by firm column into per-firm CSV files (streaming row-by-row). */
public final class CsvFirmSplitter {

  private CsvFirmSplitter() {}

  public static List<SplitResult> split(
      ReportConfigEntity config, CsvMapping mapping, Path sourceFile, Path splitsRoot)
      throws Exception {
    DateTimeFormatter dateFormatter =
        DateTimeFormatter.ofPattern(config.getDateFormat(), Locale.US);
    Map<String, FirmBucket> buckets = new LinkedHashMap<>();
    Map<String, Integer> subIds = new HashMap<>();

    CSVFormat.Builder formatBuilder =
        CSVFormat.DEFAULT.builder().setDelimiter(mapping.getDelimiter());
    if (mapping.isHasHeader()) {
      formatBuilder.setHeader().setSkipHeaderRecord(true);
    }

    try (Reader reader = Files.newBufferedReader(sourceFile, StandardCharsets.UTF_8);
        CSVParser parser = new CSVParser(reader, formatBuilder.build())) {

      List<String> headerNames =
          mapping.isHasHeader()
              ? new ArrayList<>(parser.getHeaderNames())
              : List.of();

      for (CSVRecord record : parser) {
        String firmId = required(record, mapping.getFirmIdColumn(), mapping.isHasHeader());
        String firmName = optional(record, mapping.getFirmNameColumn(), mapping.isHasHeader());
        String exchange = optional(record, mapping.getExchangeColumn(), mapping.isHasHeader());
        String profile = optional(record, mapping.getProfileColumn(), mapping.isHasHeader());
        String dateRaw = optional(record, mapping.getBusinessDateColumn(), mapping.isHasHeader());
        LocalDate businessDate =
            dateRaw == null || dateRaw.isBlank()
                ? LocalDate.now()
                : LocalDate.parse(dateRaw.trim(), dateFormatter);

        FirmBucket bucket = buckets.get(firmId);
        if (bucket == null) {
          int subId = subIds.merge(firmId, 1, Integer::sum);
          String relative =
              pathFor(config.getReportId(), config.getFormat(), businessDate, firmId, subId, "csv");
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
                  CSVFormat.DEFAULT.builder().setDelimiter(mapping.getDelimiter()).build());
          if (mapping.isHasHeader() && !headerNames.isEmpty()) {
            printer.printRecord(headerNames);
          }
          bucket =
              new FirmBucket(
                  firmId, firmName, exchange, profile, businessDate, relative, printer, headerNames);
          buckets.put(firmId, bucket);
        }

        if (mapping.isHasHeader()) {
          List<String> values = new ArrayList<>(headerNames.size());
          for (String h : headerNames) {
            values.add(record.get(h));
          }
          bucket.printer.printRecord(values);
        } else {
          bucket.printer.printRecord(record);
        }
        bucket.recordCount++;
      }
    }

    List<SplitResult> results = new ArrayList<>();
    for (FirmBucket bucket : buckets.values()) {
      bucket.printer.flush();
      bucket.printer.close();
      results.add(
          SplitResult.builder()
              .reportId(config.getReportId())
              .sourceFormat(config.getFormat())
              .businessDate(bucket.businessDate)
              .exchange(bucket.exchange == null ? "" : bucket.exchange)
              .firmId(bucket.firmId)
              .firmName(bucket.firmName == null ? "" : bucket.firmName)
              .profile(bucket.profile == null ? "" : bucket.profile)
              .relativePath(bucket.relativePath)
              .pageCount(1)
              .recordCount(bucket.recordCount)
              .lines(List.of())
              .build());
    }
    return results;
  }

  private static String pathFor(
      String reportId,
      String format,
      LocalDate businessDate,
      String firmId,
      int subId,
      String ext) {
    String fmt =
        format == null || format.isBlank() ? "csv" : format.toLowerCase(java.util.Locale.ROOT);
    return String.format(
        "%s/%s/%d/%02d/%02d/firm_%s/%04d.%s",
        reportId,
        fmt,
        businessDate.getYear(),
        businessDate.getMonthValue(),
        businessDate.getDayOfMonth(),
        firmId,
        subId,
        ext);
  }

  private static String required(CSVRecord record, String column, boolean named) {
    String value = optional(record, column, named);
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException("Missing required CSV column/value: " + column);
    }
    return value.trim();
  }

  private static String optional(CSVRecord record, String column, boolean named) {
    if (column == null || column.isBlank()) {
      return null;
    }
    if (!named) {
      return null;
    }
    if (!record.isMapped(column)) {
      return null;
    }
    String value = record.get(column);
    return value == null ? null : value.trim();
  }

  private static final class FirmBucket {
    final String firmId;
    final String firmName;
    final String exchange;
    final String profile;
    final LocalDate businessDate;
    final String relativePath;
    final CSVPrinter printer;
    final List<String> headerNames;
    int recordCount;

    FirmBucket(
        String firmId,
        String firmName,
        String exchange,
        String profile,
        LocalDate businessDate,
        String relativePath,
        CSVPrinter printer,
        List<String> headerNames) {
      this.firmId = firmId;
      this.firmName = firmName;
      this.exchange = exchange;
      this.profile = profile;
      this.businessDate = businessDate;
      this.relativePath = relativePath;
      this.printer = printer;
      this.headerNames = headerNames;
    }
  }
}
