package com.nitesh.cmod.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "cmod.gcs")
public record GcsProperties(String bucket, boolean localEmulator, String projectId) {

  public String bucketOrDefault() {
    return bucket == null || bucket.isBlank() ? "cmod-demo-bucket" : bucket;
  }
}
