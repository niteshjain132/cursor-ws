package com.nitesh.projecthub.service;

import com.nitesh.projecthub.model.GitStatus;
import com.nitesh.projecthub.model.ProjectDetail;
import com.nitesh.projecthub.model.ProjectInfo;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
public class ProjectService {

    private final Path root;

    public ProjectService(@Value("${projecthub.root:}") String rootPath) {
        if (rootPath == null || rootPath.isBlank()) {
            this.root = Path.of(System.getProperty("user.home"), "git").toAbsolutePath().normalize();
        } else {
            this.root = Path.of(rootPath).toAbsolutePath().normalize();
        }
    }

    public Path getRoot() {
        return root;
    }

    /** Fast scan for the left list — avoids heavy git status on every folder. */
    public List<ProjectInfo> listProjects() throws IOException {
        if (!Files.isDirectory(root)) {
            throw new IOException("Project root not found: " + root);
        }
        List<ProjectInfo> out = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(root)) {
            for (Path p : stream) {
                if (!Files.isDirectory(p)) continue;
                String name = p.getFileName().toString();
                if (name.startsWith(".")) continue;
                out.add(listEntry(p));
            }
        }
        out.sort(Comparator.comparing(ProjectInfo::name, String.CASE_INSENSITIVE_ORDER));
        return out;
    }

    private ProjectInfo listEntry(Path dir) {
        boolean git = Files.isDirectory(dir.resolve(".git"));
        String branch = null;
        if (git) {
            branch = runGit(dir, 3, "rev-parse", "--abbrev-ref", "HEAD").orElse("git");
        }
        return new ProjectInfo(dir.getFileName().toString(), dir, git, branch, false, null, null);
    }

    public ProjectInfo summarize(Path dir) {
        boolean git = Files.isDirectory(dir.resolve(".git"));
        String branch = null;
        boolean dirty = false;
        String lastCommit = null;
        String remote = null;
        if (git) {
            branch = runGit(dir, 5, "rev-parse", "--abbrev-ref", "HEAD").orElse(null);
            // -uno skips untracked (much faster on large trees)
            dirty = !runGit(dir, 8, "status", "--porcelain", "-uno").orElse("").isBlank();
            lastCommit = runGit(dir, 5, "log", "-1", "--pretty=%h — %s").orElse(null);
            remote = runGit(dir, 5, "remote", "get-url", "origin").orElse(null);
        }
        return new ProjectInfo(dir.getFileName().toString(), dir, git, branch, dirty, lastCommit, remote);
    }

    public ProjectDetail detail(String name) throws IOException {
        Path dir = resolveProject(name);
        ProjectInfo info = summarize(dir);

        String readmeFile = null;
        String readmeText = null;
        for (String candidate : List.of("README.md", "Readme.md", "readme.md", "README")) {
            Path r = dir.resolve(candidate);
            if (Files.isRegularFile(r)) {
                readmeFile = candidate;
                byte[] bytes = Files.readAllBytes(r);
                // Cap huge readmes so UI stays snappy
                int len = Math.min(bytes.length, 40_000);
                readmeText = new String(bytes, 0, len, StandardCharsets.UTF_8);
                if (bytes.length > len) {
                    readmeText += "\n\n… (truncated)";
                }
                break;
            }
        }

        List<ProjectDetail.FileEntry> files = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            for (Path p : stream) {
                String n = p.getFileName().toString();
                if (n.startsWith(".") && !n.equals(".gitignore")) continue;
                files.add(new ProjectDetail.FileEntry(n, Files.isDirectory(p)));
            }
        }
        files.sort(Comparator
                .comparing(ProjectDetail.FileEntry::directory).reversed()
                .thenComparing(ProjectDetail.FileEntry::name, String.CASE_INSENSITIVE_ORDER));

        return new ProjectDetail(info, readmeFile, readmeText, files);
    }

    public GitStatus gitStatus(String name) {
        Path dir = resolveProject(name);
        if (!Files.isDirectory(dir.resolve(".git"))) {
            return new GitStatus(null, true, List.of(), List.of());
        }
        String branch = runGit(dir, 5, "rev-parse", "--abbrev-ref", "HEAD").orElse(null);
        String porcelain = runGit(dir, 8, "status", "--porcelain", "-uno").orElse("");
        List<String> files = porcelain.isBlank()
                ? List.of()
                : porcelain.lines().filter(s -> !s.isBlank()).limit(80).collect(Collectors.toList());

        String branchOut = runGit(dir, 5, "branch", "--format=%(refname:short)").orElse("");
        List<String> branches = branchOut.isBlank()
                ? List.of()
                : branchOut.lines().filter(s -> !s.isBlank()).collect(Collectors.toList());

        return new GitStatus(branch, files.isEmpty(), files, branches);
    }

    public void checkout(String name, String branch) throws IOException {
        Path dir = resolveProject(name);
        GitStatus status = gitStatus(name);
        if (branch.equals(status.branch())) {
            return; // already on it — do nothing
        }
        if (!status.clean()) {
            throw new IOException("Working tree is dirty. Commit or stash before switching branches.");
        }
        String err = runGitCaptureError(dir, "checkout", branch);
        if (err != null) {
            throw new IOException(err);
        }
    }

    public void fetch(String name) throws IOException {
        Path dir = resolveProject(name);
        String err = runGitCaptureError(dir, "fetch", "--prune");
        if (err != null) {
            throw new IOException(err);
        }
    }

    public void openInVsCode(String name) throws IOException {
        Path dir = resolveProject(name);
        ProcessBuilder pb = new ProcessBuilder("code", "-n", dir.toString());
        pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
        pb.redirectError(ProcessBuilder.Redirect.DISCARD);
        pb.start();
    }

    public void revealInFinder(String name) throws IOException {
        Path dir = resolveProject(name);
        ProcessBuilder pb = new ProcessBuilder("open", dir.toString());
        pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
        pb.redirectError(ProcessBuilder.Redirect.DISCARD);
        pb.start();
    }

    private Path resolveProject(String name) {
        if (name == null || name.isBlank() || name.contains("..") || name.contains("/") || name.contains("\\")) {
            throw new IllegalArgumentException("Invalid project name");
        }
        Path full = root.resolve(name).normalize();
        if (!full.startsWith(root)) {
            throw new IllegalArgumentException("Path escapes project root");
        }
        if (!Files.isDirectory(full)) {
            throw new IllegalArgumentException("Project not found: " + name);
        }
        return full;
    }

    private Optional<String> runGit(Path dir, int timeoutSec, String... args) {
        try {
            List<String> cmd = new ArrayList<>();
            cmd.add("git");
            cmd.add("-c");
            cmd.add("core.quotepath=false");
            cmd.addAll(List.of(args));
            Process p = new ProcessBuilder(cmd)
                    .directory(dir.toFile())
                    .redirectErrorStream(true)
                    .start();
            String out;
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                out = r.lines().collect(Collectors.joining("\n")).trim();
            }
            boolean finished = p.waitFor(timeoutSec, TimeUnit.SECONDS);
            if (!finished) {
                p.destroyForcibly();
                return Optional.empty();
            }
            if (p.exitValue() != 0) {
                return Optional.empty();
            }
            return Optional.of(out);
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private String runGitCaptureError(Path dir, String... args) {
        try {
            List<String> cmd = new ArrayList<>();
            cmd.add("git");
            cmd.addAll(List.of(args));
            Process p = new ProcessBuilder(cmd)
                    .directory(dir.toFile())
                    .redirectErrorStream(true)
                    .start();
            String out;
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                out = r.lines().collect(Collectors.joining("\n")).trim();
            }
            boolean finished = p.waitFor(20, TimeUnit.SECONDS);
            if (!finished) {
                p.destroyForcibly();
                return "git command timed out";
            }
            if (p.exitValue() != 0) {
                return out.isBlank() ? "git failed (" + p.exitValue() + ")" : out;
            }
            return null;
        } catch (Exception e) {
            return e.getMessage();
        }
    }
}
