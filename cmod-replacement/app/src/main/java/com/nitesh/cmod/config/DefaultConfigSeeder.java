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

    // NITE001 — extensionless landing demo (format comes from config, not file suffix)
    reportConfigService.upsert(nite001Csv());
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

    request.setHeaderPattern("POS591");
    request.setBusinessDatePattern("BUSINESS\\s+DATE:\\s*(\\d{2}/\\d{2}/\\d{4})");
    request.setPagePattern("PAGE:\\s*(\\d+)");
    request.setFirmMetadataPattern(
        "Exch:\\s*(\\S+)\\s+Firm:\\s*(\\d+)\\s+(.+?)\\s+Origin:\\s*\\S+\\s+Position\\s+ACC:\\s*.+?\\s+Profile:\\s*(\\S+)");
    request.setDateFormat("MM/dd/yyyy");
    return request;
  }

  private static ReportConfigRequest nite001Csv() {
    ReportConfigRequest request = new ReportConfigRequest();
    request.setReportId("NITE001");
    request.setFormat("CSV");
    request.setName("NITE001 — CSV");
    request.setDescription(
        "Demo report for extensionless landing files like NITE001.test.20260809.ready. "
            + "Format comes from this config, not a .csv suffix on the input name.");
    request.setSplitColumnName("firm_id");
    request.setOutputSplitFilenamePattern(SplitFilenamePattern.DEFAULT_CSV);
    request.setInputFilenamePattern("{reportId}.{exchange}.{yyyyMMdd}.{status}");
    request.setEnabled(true);
    return request;
  }
}
