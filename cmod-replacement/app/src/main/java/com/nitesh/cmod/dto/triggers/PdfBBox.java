package com.nitesh.cmod.dto.triggers;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * PDF user-space bounding box (origin bottom-left, PDF points). Used to extract firm headers or
 * other trigger text from a fixed region instead of relying on full-page line order.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class PdfBBox {

  private double x;
  private double y;
  private double width;
  private double height;

  /** Optional 1-based page filter; null means every page. */
  private Integer page;

  public double getX() {
    return x;
  }

  public void setX(double x) {
    this.x = x;
  }

  public double getY() {
    return y;
  }

  public void setY(double y) {
    this.y = y;
  }

  public double getWidth() {
    return width;
  }

  public void setWidth(double width) {
    this.width = width;
  }

  public double getHeight() {
    return height;
  }

  public void setHeight(double height) {
    this.height = height;
  }

  public Integer getPage() {
    return page;
  }

  public void setPage(Integer page) {
    this.page = page;
  }
}
