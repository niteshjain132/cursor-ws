package com.nitesh.cmod.sidecar;

import java.util.List;

public record ExtractResponse(String format, List<String> lines, String engine) {}
