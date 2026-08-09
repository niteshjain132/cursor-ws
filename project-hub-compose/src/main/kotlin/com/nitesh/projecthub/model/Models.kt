package com.nitesh.projecthub.model

import java.nio.file.Path

data class ProjectInfo(
    val name: String,
    val path: Path,
    val git: Boolean,
    val branch: String? = null,
    val dirty: Boolean = false,
    val lastCommit: String? = null,
    val remoteUrl: String? = null,
)

data class FileEntry(val name: String, val directory: Boolean)

data class ProjectDetail(
    val info: ProjectInfo,
    val readmeFile: String?,
    val readmeText: String?,
    val files: List<FileEntry>,
)

data class GitStatus(
    val branch: String?,
    val clean: Boolean,
    val files: List<String>,
    val branches: List<String>,
)
