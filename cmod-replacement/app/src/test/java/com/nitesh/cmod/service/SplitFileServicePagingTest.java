package com.nitesh.cmod.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class SplitFileServicePagingTest {

  @Test
  void smallReportReturnsSinglePage() {
    String text = "PAGE: 1\nline a\nPAGE: 2\nline b";
    List<String> pages = SplitFileService.splitIntoPages(text, 2, false);
    assertEquals(1, pages.size());
    assertTrue(pages.get(0).contains("line a"));
  }

  @Test
  void largeReportSplitsOnPageMarkers() {
    StringBuilder sb = new StringBuilder();
    for (int i = 1; i <= 25; i++) {
      sb.append("PAGE: ").append(i).append("\ncontent ").append(i).append("\n");
    }
    List<String> pages = SplitFileService.splitIntoPages(sb.toString(), 25, true);
    assertEquals(25, pages.size());
    assertTrue(pages.get(0).contains("content 1"));
    assertTrue(pages.get(24).contains("content 25"));
  }

  @Test
  void formFeedSplitsWhenPaginated() {
    String text = "one\ftwo\fthree";
    List<String> pages = SplitFileService.splitIntoPages(text, 3, true);
    assertEquals(3, pages.size());
    assertEquals("two", pages.get(1));
  }
}
