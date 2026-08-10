package com.nitesh.cmod.dto.triggers;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Firm / split-boundary trigger. Capture groups are mapped dynamically via {@link #fields} (group
 * index or named-group name) rather than a fixed exchange/firmId/firmName/profile order.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class FirmTrigger {

  private String pattern;

  /**
   * Maps logical field names ({@code firmId}, {@code firmName}, {@code exchange}, {@code profile},
   * or any custom key) to either:
   *
   * <ul>
   *   <li>an integer capture-group index (JSON number), or
   *   <li>a named-group name (JSON string)
   * </ul>
   *
   * When omitted, the splitter resolves named groups that match the logical field names.
   */
  private Map<String, Object> fields = new LinkedHashMap<>();

  /**
   * Optional PDF region used to locate the firm header on each page. When set for PDF configs, the
   * runner prefers page-region extraction for firm detection.
   */
  private PdfBBox pdfRegion;

  public String getPattern() {
    return pattern;
  }

  public void setPattern(String pattern) {
    this.pattern = pattern;
  }

  public Map<String, Object> getFields() {
    return fields;
  }

  public void setFields(Map<String, Object> fields) {
    this.fields = fields == null ? new LinkedHashMap<>() : fields;
  }

  public PdfBBox getPdfRegion() {
    return pdfRegion;
  }

  public void setPdfRegion(PdfBBox pdfRegion) {
    this.pdfRegion = pdfRegion;
  }
}
