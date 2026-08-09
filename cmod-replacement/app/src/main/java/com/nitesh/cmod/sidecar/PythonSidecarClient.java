package com.nitesh.cmod.sidecar;

import com.nitesh.cmod.config.SidecarProperties;
import com.nitesh.cmod.parser.format.ReportFormat;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

/**
 * HTTP client for the Python extraction sidecar. Calls run on virtual threads when invoked from the
 * Loom executor.
 */
@Component
public class PythonSidecarClient {

  private static final Logger log = LoggerFactory.getLogger(PythonSidecarClient.class);

  private final SidecarProperties properties;
  private final ExecutorService virtualThreadExecutor;
  private final RestClient restClient;

  public PythonSidecarClient(SidecarProperties properties, ExecutorService virtualThreadExecutor) {
    this.properties = properties;
    this.virtualThreadExecutor = virtualThreadExecutor;
    JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory();
    factory.setReadTimeout(Duration.ofMillis(Math.max(1000, properties.readTimeoutMs())));
    this.restClient =
        RestClient.builder()
            .baseUrl(properties.baseUrlOrDefault())
            .requestFactory(factory)
            .build();
  }

  public boolean isEnabled() {
    return properties.enabled();
  }

  public List<String> extractLines(ReportFormat format, Path file) {
    if (!properties.enabled()) {
      throw new IllegalStateException("Python sidecar is disabled");
    }
    if (format != ReportFormat.HTML && format != ReportFormat.PDF) {
      throw new IllegalArgumentException("Sidecar only supports HTML and PDF, got " + format);
    }
    try {
      return virtualThreadExecutor
          .submit(() -> doExtract(format, file))
          .get();
    } catch (Exception e) {
      throw new IllegalStateException(
          "Python sidecar extract failed for " + format + ": " + e.getMessage(), e);
    }
  }

  private List<String> doExtract(ReportFormat format, Path file) {
    log.info(
        "Calling Python sidecar on virtual thread={} format={} file={}",
        Thread.currentThread().isVirtual(),
        format,
        file.getFileName());
    MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
    body.add("format", format.name());
    body.add("file", new FileSystemResource(file));
    ExtractResponse response =
        restClient
            .post()
            .uri("/extract")
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(body)
            .retrieve()
            .body(ExtractResponse.class);
    if (response == null || response.lines() == null) {
      throw new IllegalStateException("Empty sidecar response");
    }
    log.info(
        "Sidecar returned {} lines via engine={}",
        response.lines().size(),
        response.engine());
    return response.lines();
  }
}
