package com.nitesh.cmod.service;

import com.nitesh.cmod.domain.SplitFileEntity;
import com.nitesh.cmod.dto.ApiDtos.SplitContentPage;
import com.nitesh.cmod.dto.ApiDtos.SplitFileResponse;
import com.nitesh.cmod.parser.format.FormatLabels;
import com.nitesh.cmod.repository.SplitFileRepository;
import com.nitesh.cmod.storage.ObjectStorage;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SplitFileService {

  /** Preview paginates when the report has more pages than this threshold. */
  public static final int PREVIEW_PAGE_THRESHOLD = 20;

  private static final Pattern PAGE_BREAK_LINE =
      Pattern.compile("(?i)^\\s*PAGE:\\s*\\d+");

  private final SplitFileRepository repository;
  private final ObjectStorage objectStorage;

  public SplitFileService(SplitFileRepository repository, ObjectStorage objectStorage) {
    this.repository = repository;
    this.objectStorage = objectStorage;
  }

  @Transactional(readOnly = true)
  public List<SplitFileResponse> search(
      String reportId,
      String firmId,
      String exchange,
      String sourceFormat,
      LocalDate businessDate) {
    return repository
        .search(
            emptyToNull(reportId),
            emptyToNull(firmId),
            emptyToNull(exchange),
            emptyToNull(sourceFormat),
            businessDate)
        .stream()
        .map(this::toResponse)
        .toList();
  }

  @Transactional(readOnly = true)
  public SplitFileResponse get(String id) {
    return toResponse(require(id));
  }

  /**
   * Search returns DB metadata only. Download resolves the stored {@code gcsPath} via object
   * storage.
   *
   * <p>Content is buffered into a {@link ByteArrayResource} so Spring can safely measure length
   * without consuming a one-shot {@code InputStream} twice (which breaks {@code
   * InputStreamResource} downloads).
   */
  @Transactional(readOnly = true)
  public Resource loadContent(String id) {
    SplitFileEntity entity = require(id);
    String filename = downloadFileName(entity);
    byte[] bytes = readBytes(entity);
    return new ByteArrayResource(bytes) {
      @Override
      public String getFilename() {
        return filename;
      }
    };
  }

  @Transactional(readOnly = true)
  public String downloadFileName(String id) {
    return downloadFileName(require(id));
  }

  private static String downloadFileName(SplitFileEntity entity) {
    String storage = entity.getStoragePath() == null ? "" : entity.getStoragePath();
    String gcs = entity.getGcsPath() == null ? "" : entity.getGcsPath();
    String source = storage.isBlank() ? gcs : storage;
    String ext = "txt";
    int slash = Math.max(source.lastIndexOf('/'), source.lastIndexOf('\\'));
    String leaf = slash >= 0 ? source.substring(slash + 1) : source;
    int dot = leaf.lastIndexOf('.');
    if (dot >= 0 && dot < leaf.length() - 1) {
      ext = leaf.substring(dot + 1);
    } else if (entity.getSourceFormat() != null) {
      ext = entity.getSourceFormat().equalsIgnoreCase("CSV") ? "csv" : "txt";
    }
    String format =
        entity.getSourceFormat() == null
            ? "unk"
            : entity.getSourceFormat().toLowerCase(Locale.ROOT);
    return entity.getReportId()
        + "_"
        + format
        + "_firm_"
        + entity.getFirmId()
        + "_"
        + entity.getBusinessDate()
        + "."
        + ext;
  }

  @Transactional(readOnly = true)
  public MediaType mediaTypeFor(String id) {
    return mediaTypeFor(require(id));
  }

  @Transactional(readOnly = true)
  public String gcsUriFor(String id) {
    return require(id).getGcsPath();
  }

  /**
   * Returns one preview page of split content. When {@code pageCount > 20}, content is sliced into
   * pages; otherwise the full document is returned as a single page.
   */
  @Transactional(readOnly = true)
  public SplitContentPage contentPage(String id, int requestedPage) {
    SplitFileEntity entity = require(id);
    MediaType mediaType = mediaTypeFor(entity);
    String contentType = mediaType.toString();
    int declaredPages = Math.max(1, entity.getPageCount());
    boolean paginated = declaredPages > PREVIEW_PAGE_THRESHOLD;

    byte[] bytes = readBytes(entity);
    String formatHint =
        FormatLabels.inferFromPaths(
            entity.getSourceFormat(),
            entity.getStoragePath(),
            entity.getGcsPath(),
            entity.getSourceFileName());

    if (mediaType.equals(MediaType.APPLICATION_PDF)
        || "pdf".equalsIgnoreCase(formatHint)) {
      int page = clampPage(requestedPage, paginated ? declaredPages : 1);
      return new SplitContentPage(
          entity.getId(),
          entity.getReportId(),
          entity.getFirmId(),
          formatHint,
          declaredPages,
          page,
          paginated ? declaredPages : 1,
          paginated,
          contentType,
          null,
          entity.getGcsPath());
    }

    String text = new String(bytes, StandardCharsets.UTF_8);
    List<String> pages = splitIntoPages(text, declaredPages, paginated);
    // Prefer real slice count when natural breaks exceed the threshold
    boolean needsPager = pages.size() > PREVIEW_PAGE_THRESHOLD;
    if (!needsPager && !paginated) {
      pages = List.of(text);
    }
    int totalPages = pages.size();
    int page = clampPage(requestedPage, totalPages);
    String content = pages.get(page - 1);

    return new SplitContentPage(
        entity.getId(),
        entity.getReportId(),
        entity.getFirmId(),
        formatHint,
        declaredPages,
        page,
        totalPages,
        needsPager,
        contentType,
        content,
        entity.getGcsPath());
  }

  private byte[] readBytes(SplitFileEntity entity) {
    try {
      if (!objectStorage.exists(entity.getGcsPath())) {
        throw new ResponseStatusException(
            HttpStatus.NOT_FOUND, "GCS object missing for " + entity.getGcsPath());
      }
      try (InputStream in = objectStorage.open(entity.getGcsPath())) {
        return in.readAllBytes();
      }
    } catch (ResponseStatusException e) {
      throw e;
    } catch (Exception e) {
      throw new ResponseStatusException(
          HttpStatus.INTERNAL_SERVER_ERROR,
          "Failed to open GCS object " + entity.getGcsPath() + ": " + e.getMessage(),
          e);
    }
  }

  private static int clampPage(int requestedPage, int totalPages) {
    if (totalPages < 1) {
      return 1;
    }
    if (requestedPage < 1) {
      return 1;
    }
    return Math.min(requestedPage, totalPages);
  }

  /**
   * Build preview pages. For large reports ({@code paginated=true}) always return one logical page
   * per slice. For smaller reports return a single combined page unless natural page breaks exist.
   */
  static List<String> splitIntoPages(String text, int declaredPages, boolean paginated) {
    if (text == null) {
      return List.of("");
    }
    List<String> byFormFeed = splitFormFeed(text);
    if (byFormFeed.size() > 1) {
      return paginated || byFormFeed.size() > PREVIEW_PAGE_THRESHOLD
          ? byFormFeed
          : List.of(text);
    }

    List<String> byPageMarker = splitByPageMarker(text);
    if (byPageMarker.size() > 1) {
      return paginated || byPageMarker.size() > PREVIEW_PAGE_THRESHOLD
          ? byPageMarker
          : List.of(text);
    }

    if (!paginated) {
      return List.of(text);
    }

    // Fall back: divide lines evenly across declared page count
    String[] lines = text.split("\\R", -1);
    int pages = Math.max(1, declaredPages);
    int perPage = Math.max(1, (int) Math.ceil(lines.length / (double) pages));
    List<String> out = new ArrayList<>(pages);
    for (int i = 0; i < lines.length; i += perPage) {
      int end = Math.min(lines.length, i + perPage);
      out.add(String.join("\n", Arrays.asList(lines).subList(i, end)));
    }
    if (out.isEmpty()) {
      out.add("");
    }
    return out;
  }

  private static List<String> splitFormFeed(String text) {
    if (text.indexOf('\f') < 0) {
      return List.of(text);
    }
    String[] parts = text.split("\\f", -1);
    List<String> out = new ArrayList<>();
    for (String part : parts) {
      if (!part.isBlank() || out.isEmpty()) {
        out.add(part);
      }
    }
    return out.isEmpty() ? List.of(text) : out;
  }

  private static List<String> splitByPageMarker(String text) {
    String[] lines = text.split("\\R", -1);
    List<String> pages = new ArrayList<>();
    StringBuilder current = new StringBuilder();
    boolean started = false;
    for (String line : lines) {
      if (PAGE_BREAK_LINE.matcher(line).find() && started) {
        pages.add(current.toString());
        current = new StringBuilder();
      }
      if (current.length() > 0) {
        current.append('\n');
      }
      current.append(line);
      started = true;
    }
    if (started) {
      pages.add(current.toString());
    }
    return pages.size() > 1 ? pages : List.of(text);
  }

  private MediaType mediaTypeFor(SplitFileEntity entity) {
    String hint =
        ((entity.getStoragePath() == null ? "" : entity.getStoragePath())
                + " "
                + (entity.getGcsPath() == null ? "" : entity.getGcsPath())
                + " "
                + (entity.getSourceFormat() == null ? "" : entity.getSourceFormat()))
            .toLowerCase(Locale.ROOT);
    if (hint.contains(".csv") || hint.contains("csv")) {
      return MediaType.parseMediaType("text/csv");
    }
    if (hint.contains(".html") || hint.contains(".htm") || hint.contains("html")) {
      return MediaType.TEXT_HTML;
    }
    if (hint.contains(".pdf") || hint.contains("pdf")) {
      return MediaType.APPLICATION_PDF;
    }
    return MediaType.TEXT_PLAIN;
  }

  private SplitFileEntity require(String id) {
    return repository
        .findById(id)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Split file not found: " + id));
  }

  private static String emptyToNull(String value) {
    return value == null || value.isBlank() ? null : value.trim();
  }

  private SplitFileResponse toResponse(SplitFileEntity e) {
    String format =
        FormatLabels.inferFromPaths(
            e.getSourceFormat(), e.getStoragePath(), e.getGcsPath(), e.getSourceFileName());
    return new SplitFileResponse(
        e.getId(),
        e.getReportId(),
        format,
        e.getBusinessDate(),
        e.getExchange(),
        e.getFirmId(),
        e.getFirmName(),
        e.getProfile(),
        e.getGcsPath(),
        e.getPageCount(),
        e.getRecordCount(),
        e.getSourceFileName(),
        e.getJobId(),
        e.getCreatedAt());
  }
}
