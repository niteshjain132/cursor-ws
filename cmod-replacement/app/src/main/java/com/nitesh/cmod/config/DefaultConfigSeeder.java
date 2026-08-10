package com.nitesh.cmod.config;

import com.nitesh.cmod.dto.ReportConfigRequest;
import com.nitesh.cmod.parser.ReadyFilenameParser;
import com.nitesh.cmod.parser.SplitFilenamePattern;
import com.nitesh.cmod.service.ReportConfigService;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class DefaultConfigSeeder implements ApplicationRunner {

  private final ReportConfigService reportConfigService;

  public DefaultConfigSeeder(ReportConfigService reportConfigService) {
    this.reportConfigService = reportConfigService;
  }

  @Override
  public void run(ApplicationArguments args) {
    if (!reportConfigService.list().isEmpty()) {
      return;
    }
    // Classic multi-format demo (explicit format on upload)
    for (String format : List.of("TEXT", "HTML", "PDF")) {
      reportConfigService.upsert(basePos591(format));
    }
    // POS591 CSV — also usable via classic upload
    reportConfigService.upsert(basePos591("CSV"));

    // NITE001 — landing demo with inputFilenamePattern ending in .csv
    reportConfigService.upsert(nite001Csv());

    // FCM001 — PDF with dynamic triggers{} (not hardcoded firm group order)
    reportConfigService.upsert(fcm001Pdf());
  }

  private static ReportConfigRequest basePos591(String format) {
    ReportConfigRequest request = new ReportConfigRequest();
    request.setReportId("POS591");
    request.setFormat(format);
    request.setName("POS591 — " + format);
    request.setDescription(
        "CME POS591 clearing report onboarded for "
            + format
            + " only. Other formats require their own config row.");
    request.setEnabled(true);
    request.setInputFilenamePattern(ReadyFilenameParser.DEFAULT_INPUT_PATTERN);

    if ("CSV".equals(format)) {
      request.setSplitColumnName("firm_id");
      request.setOutputSplitFilenamePattern(SplitFilenamePattern.DEFAULT_CSV);
      return request;
    }

    // Prefer triggers for line-oriented formats (flat fields still derived for compatibility).
    com.nitesh.cmod.dto.triggers.SplitTriggers triggers =
        new com.nitesh.cmod.dto.triggers.SplitTriggers();
    com.nitesh.cmod.dto.triggers.TriggerPattern header =
        new com.nitesh.cmod.dto.triggers.TriggerPattern();
    header.setPattern("POS591");
    triggers.setHeader(header);
    com.nitesh.cmod.dto.triggers.TriggerPattern businessDate =
        new com.nitesh.cmod.dto.triggers.TriggerPattern();
    businessDate.setPattern("BUSINESS\\s+DATE:\\s*(\\d{2}/\\d{2}/\\d{4})");
    businessDate.setGroup(1);
    triggers.setBusinessDate(businessDate);
    com.nitesh.cmod.dto.triggers.TriggerPattern page =
        new com.nitesh.cmod.dto.triggers.TriggerPattern();
    page.setPattern("PAGE:\\s*(\\d+)");
    page.setGroup(1);
    triggers.setPage(page);
    com.nitesh.cmod.dto.triggers.FirmTrigger firm = new com.nitesh.cmod.dto.triggers.FirmTrigger();
    firm.setPattern(
        "Exch:\\s*(\\S+)\\s+Firm:\\s*(\\d+)\\s+(.+?)\\s+Origin:\\s*\\S+\\s+Position\\s+ACC:\\s*.+?\\s+Profile:\\s*(\\S+)");
    firm.setFields(
        java.util.Map.of(
            "exchange", 1,
            "firmId", 2,
            "firmName", 3,
            "profile", 4));
    triggers.setFirm(firm);
    triggers.setSplitOn("firmId");
    request.setTriggers(triggers);
    request.setDateFormat("MM/dd/yyyy");
    return request;
  }

  private static ReportConfigRequest nite001Csv() {
    ReportConfigRequest request = new ReportConfigRequest();
    request.setReportId("NITE001");
    request.setFormat("CSV");
    request.setName("NITE001 — CSV");
    request.setDescription(
        "Demo report for landing files like NITE001.test.20260809.ready.csv. "
            + "inputFilenamePattern is part of the JSON config.");
    request.setSplitColumnName("firm_id");
    request.setOutputSplitFilenamePattern(SplitFilenamePattern.DEFAULT_CSV);
    request.setInputFilenamePattern("{reportId}.{exchange}.{yyyyMMdd}.{status}.csv");
    request.setEnabled(true);
    return request;
  }

  private static ReportConfigRequest fcm001Pdf() {
    ReportConfigRequest request = new ReportConfigRequest();
    request.setReportId("FCM001");
    request.setFormat("PDF");
    request.setName("FCM001 — PDF");
    request.setDescription(
        "FCM001 firm statement split by Firm via triggers{}. "
            + "Landing example: FCM001.CME.20260810.ready.pdf");
    request.setInputFilenamePattern("{reportId}.{exchange}.{yyyyMMdd}.{status}.pdf");
    request.setDateFormat("MM/dd/yyyy");
    request.setEnabled(true);

    com.nitesh.cmod.dto.triggers.SplitTriggers triggers =
        new com.nitesh.cmod.dto.triggers.SplitTriggers();
    com.nitesh.cmod.dto.triggers.TriggerPattern header =
        new com.nitesh.cmod.dto.triggers.TriggerPattern();
    header.setPattern("FCM001");
    triggers.setHeader(header);
    com.nitesh.cmod.dto.triggers.TriggerPattern businessDate =
        new com.nitesh.cmod.dto.triggers.TriggerPattern();
    businessDate.setPattern("AS OF:\\s*(\\d{2}/\\d{2}/\\d{4})");
    businessDate.setGroup(1);
    businessDate.setDateFormat("MM/dd/yyyy");
    triggers.setBusinessDate(businessDate);
    com.nitesh.cmod.dto.triggers.TriggerPattern page =
        new com.nitesh.cmod.dto.triggers.TriggerPattern();
    page.setPattern("SHEET:\\s*(\\d+)");
    page.setGroup(1);
    triggers.setPage(page);
    com.nitesh.cmod.dto.triggers.FirmTrigger firm = new com.nitesh.cmod.dto.triggers.FirmTrigger();
    firm.setPattern(
        "MEMBER FIRM\\s+(?<firmId>\\d+)\\s+(?<firmName>.+?)\\s+EXCHANGE\\s+(?<exchange>\\S+)\\s+ACCOUNT TYPE\\s+(?<profile>\\S+)");
    firm.setFields(
        java.util.Map.of(
            "firmId", "firmId",
            "firmName", "firmName",
            "exchange", "exchange",
            "profile", "profile"));
    triggers.setFirm(firm);
    triggers.setSplitOn("firmId");
    com.nitesh.cmod.dto.triggers.TriggerPattern dataRow =
        new com.nitesh.cmod.dto.triggers.TriggerPattern();
    dataRow.setPattern("^\\s*\\d{2}/\\d{2}/\\d{4}\\s+");
    triggers.setDataRow(dataRow);
    request.setTriggers(triggers);
    return request;
  }
}
