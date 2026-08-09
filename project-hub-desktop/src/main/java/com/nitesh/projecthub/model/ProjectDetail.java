package com.nitesh.projecthub.model;

import java.util.List;

public record ProjectDetail(
        ProjectInfo info,
        String readmeFile,
        String readmeText,
        List<FileEntry> files
) {
    public record FileEntry(String name, boolean directory) {}
}
