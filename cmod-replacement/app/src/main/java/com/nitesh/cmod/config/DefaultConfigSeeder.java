package com.nitesh.cmod.config;

import com.nitesh.cmod.dto.CsvMapping;
import com.nitesh.cmod.dto.ReportConfigRequest;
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
    ReportConfigRequest request = new ReportConfigRequest();
    request.setReportId("POS591");
    request.setName("Daily Trade and Position Register");
    request.setDescription(
        "CME POS591 clearing report — supports TEXT/HTML/PDF (line state machine) and CSV (column split).");
    request.setHeaderPattern("POS591");
    request.setBusinessDatePattern("BUSINESS\\s+DATE:\\s*(\\d{2}/\\d{2}/\\d{4})");
    request.setPagePattern("PAGE:\\s*(\\d+)");
    request.setFirmMetadataPattern(
        "Exch:\\s*(\\S+)\\s+Firm:\\s*(\\d+)\\s+(.+?)\\s+Origin:\\s*\\S+\\s+Position\\s+ACC:\\s*.+?\\s+Profile:\\s*(\\S+)");
    request.setDateFormat("MM/dd/yyyy");
    request.setSupportedFormats(List.of("TEXT", "HTML", "PDF", "CSV"));
    CsvMapping csv = new CsvMapping();
    csv.setHasHeader(true);
    csv.setDelimiter(',');
    csv.setFirmIdColumn("firm_id");
    csv.setFirmNameColumn("firm_name");
    csv.setExchangeColumn("exchange");
    csv.setBusinessDateColumn("business_date");
    csv.setProfileColumn("profile");
    csv.setReportIdColumn("report_id");
    request.setCsv(csv);
    request.setEnabled(true);
    reportConfigService.upsert(request);
  }
}
