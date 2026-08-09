package com.nitesh.cmod.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public class CsvMapping {

  private boolean hasHeader = true;
  private char delimiter = ',';
  private String firmIdColumn = "firm_id";
  private String firmNameColumn = "firm_name";
  private String exchangeColumn = "exchange";
  private String businessDateColumn = "business_date";
  private String profileColumn = "profile";
  private String reportIdColumn = "report_id";

  public boolean isHasHeader() {
    return hasHeader;
  }

  public void setHasHeader(boolean hasHeader) {
    this.hasHeader = hasHeader;
  }

  public char getDelimiter() {
    return delimiter;
  }

  public void setDelimiter(char delimiter) {
    this.delimiter = delimiter;
  }

  public String getFirmIdColumn() {
    return firmIdColumn;
  }

  public void setFirmIdColumn(String firmIdColumn) {
    this.firmIdColumn = firmIdColumn;
  }

  public String getFirmNameColumn() {
    return firmNameColumn;
  }

  public void setFirmNameColumn(String firmNameColumn) {
    this.firmNameColumn = firmNameColumn;
  }

  public String getExchangeColumn() {
    return exchangeColumn;
  }

  public void setExchangeColumn(String exchangeColumn) {
    this.exchangeColumn = exchangeColumn;
  }

  public String getBusinessDateColumn() {
    return businessDateColumn;
  }

  public void setBusinessDateColumn(String businessDateColumn) {
    this.businessDateColumn = businessDateColumn;
  }

  public String getProfileColumn() {
    return profileColumn;
  }

  public void setProfileColumn(String profileColumn) {
    this.profileColumn = profileColumn;
  }

  public String getReportIdColumn() {
    return reportIdColumn;
  }

  public void setReportIdColumn(String reportIdColumn) {
    this.reportIdColumn = reportIdColumn;
  }
}
