package com.nitesh.cmod.config;

import com.nitesh.cmod.dto.ReportConfigRequest;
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
    // One onboarded config per format — same reportId allowed only with different format keys.
    for (String format : List.of("TEXT", "HTML", "PDF", "CSV")) {
      reportConfigService.upsert(basePos591(format));
    }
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

    if ("CSV".equals(format)) {
      request.setSplitColumnName("firm_id");
      request.setOutputSplitFilenamePattern(SplitFilenamePattern.DEFAULT_CSV);
      return request;
    }

    request.setHeaderPattern("POS591");
    request.setBusinessDatePattern("BUSINESS\\s+DATE:\\s*(\\d{2}/\\d{2}/\\d{4})");
    request.setPagePattern("PAGE:\\s*(\\d+)");
    request.setFirmMetadataPattern(
        "Exch:\\s*(\\S+)\\s+Firm:\\s*(\\d+)\\s+(.+?)\\s+Origin:\\s*\\S+\\s+Position\\s+ACC:\\s*.+?\\s+Profile:\\s*(\\S+)");
    request.setDateFormat("MM/dd/yyyy");
    return request;
  }
}
