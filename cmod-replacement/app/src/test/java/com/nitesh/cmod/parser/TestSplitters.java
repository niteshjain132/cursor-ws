package com.nitesh.cmod.parser;

import com.nitesh.cmod.config.SidecarProperties;
import com.nitesh.cmod.sidecar.PythonSidecarClient;
import java.util.concurrent.Executors;

final class TestSplitters {

  private TestSplitters() {}

  static ReportSplitRunner runner() {
    SidecarProperties props = new SidecarProperties(false, "http://localhost:8091", 2000, 30000);
    return new ReportSplitRunner(
        new PythonSidecarClient(props, Executors.newVirtualThreadPerTaskExecutor()));
  }
}
