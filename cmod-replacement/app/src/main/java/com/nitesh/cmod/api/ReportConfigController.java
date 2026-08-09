package com.nitesh.cmod.api;

import com.nitesh.cmod.dto.ApiDtos.ReportConfigResponse;
import com.nitesh.cmod.dto.ReportConfigRequest;
import com.nitesh.cmod.service.ReportConfigService;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/configs")
public class ReportConfigController {

  private final ReportConfigService reportConfigService;

  public ReportConfigController(ReportConfigService reportConfigService) {
    this.reportConfigService = reportConfigService;
  }

  @GetMapping
  public List<ReportConfigResponse> list() {
    return reportConfigService.list();
  }

  @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
  public ReportConfigResponse upsertJson(@Valid @RequestBody ReportConfigRequest request) {
    return reportConfigService.upsert(request);
  }

  @PostMapping(path = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ReportConfigResponse uploadJsonFile(@RequestPart("file") MultipartFile file)
      throws Exception {
    String json = new String(file.getBytes(), StandardCharsets.UTF_8);
    return reportConfigService.upsertFromJson(json);
  }

  @DeleteMapping("/{reportId}/{format}")
  public Map<String, String> delete(
      @PathVariable String reportId, @PathVariable String format) {
    reportConfigService.delete(reportId, format);
    return Map.of("status", "deleted", "reportId", reportId, "format", format.toUpperCase());
  }

  /** Back-compat: require format query param so reportId alone is never ambiguous. */
  @DeleteMapping("/{reportId}")
  public Map<String, String> deleteWithQuery(
      @PathVariable String reportId, @RequestParam("format") String format) {
    return delete(reportId, format);
  }
}
