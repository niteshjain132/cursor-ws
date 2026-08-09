package com.nitesh.cmod.config;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LoomConfig {

  /** Virtual-thread executor for blocking sidecar / GCS I/O under Project Loom. */
  @Bean(destroyMethod = "close")
  ExecutorService virtualThreadExecutor() {
    return Executors.newVirtualThreadPerTaskExecutor();
  }
}
