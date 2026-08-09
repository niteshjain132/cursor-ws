package com.nitesh.cmod.config;

import com.nitesh.cmod.config.StorageProperties;
import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Configuration;

@Configuration
public class StorageBootstrap {

  private final StorageProperties storageProperties;

  public StorageBootstrap(StorageProperties storageProperties) {
    this.storageProperties = storageProperties;
  }

  @PostConstruct
  void init() throws Exception {
    storageProperties.ensureDirectories();
  }
}
