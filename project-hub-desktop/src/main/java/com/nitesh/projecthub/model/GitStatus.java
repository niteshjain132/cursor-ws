package com.nitesh.projecthub.model;

import java.util.List;

public record GitStatus(
        String branch,
        boolean clean,
        List<String> files,
        List<String> branches
) {
}
