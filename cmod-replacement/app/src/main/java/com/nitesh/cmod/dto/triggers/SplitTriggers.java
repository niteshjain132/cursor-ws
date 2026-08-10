package com.nitesh.cmod.dto.triggers;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Dynamic split triggers for TEXT / HTML / PDF reports. Prefer this over flat {@code
 * headerPattern} / {@code firmMetadataPattern} fields so each report can define its own patterns
 * and capture-group mappings.
 *
 * <p>Example:
 *
 * <pre>{@code
 * "triggers": {
 *   "header": { "pattern": "FCM001" },
 *   "businessDate": { "pattern": "AS OF:\\s*(\\d{2}/\\d{2}/\\d{4})", "group": 1 },
 *   "page": { "pattern": "SHEET:\\s*(\\d+)", "group": 1 },
 *   "firm": {
 *     "pattern": "MEMBER FIRM\\s+(?<firmId>\\d+)\\s+(?<firmName>.+?)\\s+EXCHANGE\\s+(?<exchange>\\S+)",
 *     "fields": { "firmId": "firmId", "firmName": "firmName", "exchange": "exchange" }
 *   },
 *   "splitOn": "firmId",
 *   "dataRow": { "pattern": "^\\s*\\d{2}/\\d{2}/\\d{4}\\b" }
 * }
 * }</pre>
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class SplitTriggers {

  private TriggerPattern header;
  private TriggerPattern businessDate;
  private TriggerPattern page;
  private FirmTrigger firm;
  private TriggerPattern dataRow;

  /** Logical firm field used as the split key. Default {@code firmId}. */
  private String splitOn = "firmId";

  /**
   * Optional named PDF regions (e.g. {@code firmHeader}) for coordinate-based extraction. The
   * firm trigger may also carry its own {@link FirmTrigger#getPdfRegion()}.
   */
  private Map<String, PdfBBox> pdfRegions = new LinkedHashMap<>();

  public TriggerPattern getHeader() {
    return header;
  }

  public void setHeader(TriggerPattern header) {
    this.header = header;
  }

  public TriggerPattern getBusinessDate() {
    return businessDate;
  }

  public void setBusinessDate(TriggerPattern businessDate) {
    this.businessDate = businessDate;
  }

  public TriggerPattern getPage() {
    return page;
  }

  public void setPage(TriggerPattern page) {
    this.page = page;
  }

  public FirmTrigger getFirm() {
    return firm;
  }

  public void setFirm(FirmTrigger firm) {
    this.firm = firm;
  }

  public TriggerPattern getDataRow() {
    return dataRow;
  }

  public void setDataRow(TriggerPattern dataRow) {
    this.dataRow = dataRow;
  }

  public String getSplitOn() {
    return splitOn;
  }

  public void setSplitOn(String splitOn) {
    this.splitOn = splitOn;
  }

  public Map<String, PdfBBox> getPdfRegions() {
    return pdfRegions;
  }

  public void setPdfRegions(Map<String, PdfBBox> pdfRegions) {
    this.pdfRegions = pdfRegions == null ? new LinkedHashMap<>() : pdfRegions;
  }

  public boolean isPresent() {
    return header != null
        || businessDate != null
        || page != null
        || firm != null
        || dataRow != null
        || (pdfRegions != null && !pdfRegions.isEmpty());
  }
}
