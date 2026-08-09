package com.nitesh.projecthub.service

import com.nitesh.projecthub.model.FileEntry
import com.nitesh.projecthub.model.GitStatus
import com.nitesh.projecthub.model.ProjectDetail
import com.nitesh.projecthub.model.ProjectInfo
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readBytes

@Service
class ProjectService(
    @Value("\${projecthub.root:}") rootPath: String,
) {
    val root: Path = if (rootPath.isBlank()) {
        Path.of(System.getProperty("user.home"), "git").toAbsolutePath().normalize()
    } else {
        Path.of(rootPath).toAbsolutePath().normalize()
    }

    fun listProjects(): List<ProjectInfo> {
        require(root.isDirectory()) { "Project root not found: $root" }
        return root.listDirectoryEntries()
            .filter { it.isDirectory() && !it.name.startsWith(".") }
            .map { listEntry(it) }
            .sortedBy { it.name.lowercase() }
    }

    private fun listEntry(dir: Path): ProjectInfo {
        val git = dir.resolve(".git").isDirectory()
        val branch = if (git) runGit(dir, 3, "rev-parse", "--abbrev-ref", "HEAD") else null
        return ProjectInfo(dir.name, dir, git, branch)
    }

    fun detail(name: String): ProjectDetail {
        val dir = resolve(name)
        val info = summarize(dir)
        var readmeFile: String? = null
        var readmeText: String? = null
        for (candidate in listOf("README.md", "Readme.md", "readme.md", "README")) {
            val r = dir.resolve(candidate)
            if (r.isRegularFile()) {
                readmeFile = candidate
                val bytes = r.readBytes()
                val len = minOf(bytes.size, 40_000)
                readmeText = String(bytes, 0, len, StandardCharsets.UTF_8) +
                    if (bytes.size > len) "\n\n… (truncated)" else ""
                break
            }
        }
        val files = dir.listDirectoryEntries()
            .filter { !it.name.startsWith(".") || it.name == ".gitignore" }
            .map { FileEntry(it.name, it.isDirectory()) }
            .sortedWith(compareByDescending<FileEntry> { it.directory }.thenBy { it.name.lowercase() })
        return ProjectDetail(info, readmeFile, readmeText, files)
    }

    private fun summarize(dir: Path): ProjectInfo {
        val git = dir.resolve(".git").isDirectory()
        if (!git) return ProjectInfo(dir.name, dir, false)
        val branch = runGit(dir, 5, "rev-parse", "--abbrev-ref", "HEAD")
        val dirty = !runGit(dir, 8, "status", "--porcelain", "-uno").isNullOrBlank()
        val lastCommit = runGit(dir, 5, "log", "-1", "--pretty=%h — %s")
        val remote = runGit(dir, 5, "remote", "get-url", "origin")
        return ProjectInfo(dir.name, dir, true, branch, dirty, lastCommit, remote)
    }

    fun gitStatus(name: String): GitStatus {
        val dir = resolve(name)
        if (!dir.resolve(".git").isDirectory()) {
            return GitStatus(null, true, emptyList(), emptyList())
        }
        val branch = runGit(dir, 5, "rev-parse", "--abbrev-ref", "HEAD")
        val porcelain = runGit(dir, 8, "status", "--porcelain", "-uno").orEmpty()
        val files = porcelain.lines().filter { it.isNotBlank() }.take(80)
        val branchOut = runGit(dir, 5, "branch", "--format=%(refname:short)").orEmpty()
        val branches = branchOut.lines().filter { it.isNotBlank() }
        return GitStatus(branch, files.isEmpty(), files, branches)
    }

    fun checkout(name: String, branch: String) {
        val dir = resolve(name)
        val status = gitStatus(name)
        if (branch == status.branch) return
        require(status.clean) { "Working tree is dirty. Commit or stash before switching branches." }
        runGitOrThrow(dir, "checkout", branch)
    }

    fun fetch(name: String) {
        runGitOrThrow(resolve(name), "fetch", "--prune")
    }

    fun openInVsCode(name: String) {
        val dir = resolve(name)
        ProcessBuilder("code", "-n", dir.toString())
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
    }

    fun revealInFinder(name: String) {
        val dir = resolve(name)
        ProcessBuilder("open", dir.toString())
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
    }

    private fun resolve(name: String): Path {
        require(name.isNotBlank() && ".." !in name && "/" !in name && "\\" !in name) {
            "Invalid project name"
        }
        val full = root.resolve(name).normalize()
        require(full.startsWith(root)) { "Path escapes project root" }
        require(full.isDirectory()) { "Project not found: $name" }
        return full
    }

    private fun runGit(dir: Path, timeoutSec: Long, vararg args: String): String? {
        return try {
            val cmd = mutableListOf("git", "-c", "core.quotepath=false")
            cmd.addAll(args)
            val p = ProcessBuilder(cmd).directory(dir.toFile()).redirectErrorStream(true).start()
            val out = p.inputStream.bufferedReader(StandardCharsets.UTF_8).readText().trim()
            if (!p.waitFor(timeoutSec, TimeUnit.SECONDS)) {
                p.destroyForcibly()
                return null
            }
            if (p.exitValue() != 0) null else out
        } catch (_: Exception) {
            null
        }
    }

    private fun runGitOrThrow(dir: Path, vararg args: String) {
        val cmd = mutableListOf("git")
        cmd.addAll(args)
        val p = ProcessBuilder(cmd).directory(dir.toFile()).redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader(StandardCharsets.UTF_8).readText().trim()
        if (!p.waitFor(20, TimeUnit.SECONDS)) {
            p.destroyForcibly()
            error("git command timed out")
        }
        if (p.exitValue() != 0) error(out.ifBlank { "git failed (${p.exitValue()})" })
    }
}
