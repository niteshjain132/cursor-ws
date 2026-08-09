package com.nitesh.cmod.config;

import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "cmod.storage")
public record StorageProperties(String root, String splitsDir, String uploadsDir) {

  public Path splitsPath() {
    return Path.of(splitsDir);
  }

  public Path uploadsPath() {
    return Path.of(uploadsDir);
  }

  public void ensureDirectories() throws Exception {
    Files.createDirectories(splitsPath());
    Files.createDirectories(uploadsPath());
  }
}
