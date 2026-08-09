package com.nitesh.cmod.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "cmod.sidecar")
public record SidecarProperties(boolean enabled, String baseUrl, int connectTimeoutMs, int readTimeoutMs) {

  public String baseUrlOrDefault() {
    return baseUrl == null || baseUrl.isBlank() ? "http://localhost:8091" : baseUrl;
  }
}
