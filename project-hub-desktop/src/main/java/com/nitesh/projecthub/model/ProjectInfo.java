package com.nitesh.projecthub.model;

import java.nio.file.Path;
import java.util.List;

public record ProjectInfo(
        String name,
        Path path,
        boolean git,
        String branch,
        boolean dirty,
        String lastCommit,
        String remoteUrl
) {
}
