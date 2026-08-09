package com.nitesh.cmod;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class CmodReplacementApplication {

  public static void main(String[] args) {
    SpringApplication.run(CmodReplacementApplication.class, args);
  }
}
