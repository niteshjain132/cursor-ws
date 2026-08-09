import cors from "cors";
import express from "express";
import fs from "node:fs/promises";
import os from "node:os";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { spawn } from "node:child_process";
import simpleGit from "simple-git";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(
  process.env.PROJECT_HUB_ROOT || path.join(os.homedir(), "git")
);
const API_PORT = Number(process.env.PROJECT_HUB_API_PORT || 3334);
const IS_PROD = process.env.NODE_ENV === "production";

const app = express();
app.use(cors({ origin: true }));
app.use(express.json());

function assertSafeName(name) {
  if (!name || name.includes("..") || name.includes("/") || name.includes("\\")) {
    const err = new Error("Invalid project name");
    err.status = 400;
    throw err;
  }
  return name;
}

function projectPath(name) {
  const safe = assertSafeName(name);
  const full = path.resolve(ROOT, safe);
  if (full !== ROOT && !full.startsWith(ROOT + path.sep)) {
    const err = new Error("Path escapes project root");
    err.status = 400;
    throw err;
  }
  return full;
}

async function isGitRepo(dir) {
  try {
    await fs.access(path.join(dir, ".git"));
    return true;
  } catch {
    return false;
  }
}

async function gitSummary(dir) {
  const git = simpleGit(dir);
  const [status, log] = await Promise.all([
    git.status(),
    git.log({ maxCount: 1 }).catch(() => ({ latest: null })),
  ]);
  const remotes = await git.getRemotes(true).catch(() => []);
  const origin = remotes.find((r) => r.name === "origin");
  return {
    branch: status.current || null,
    tracking: status.tracking || null,
    dirty: Boolean(
      status.files?.length ||
        status.not_added?.length ||
        status.created?.length ||
        status.deleted?.length ||
        status.modified?.length ||
        status.renamed?.length ||
        status.staged?.length
    ),
    ahead: status.ahead || 0,
    behind: status.behind || 0,
    lastCommit: log.latest
      ? {
          hash: log.latest.hash.slice(0, 7),
          message: log.latest.message,
          date: log.latest.date,
          author: log.latest.author_name,
        }
      : null,
    remoteUrl: origin?.refs?.fetch || null,
  };
}

async function listProjects() {
  let entries;
  try {
    entries = await fs.readdir(ROOT, { withFileTypes: true });
  } catch (e) {
    const err = new Error(`Cannot read project root: ${ROOT}`);
    err.status = 500;
    throw err;
  }

  const dirs = entries
    .filter((e) => e.isDirectory() && !e.name.startsWith("."))
    .map((e) => e.name)
    .sort((a, b) => a.localeCompare(b));

  const projects = await Promise.all(
    dirs.map(async (name) => {
      const full = path.join(ROOT, name);
      const git = await isGitRepo(full);
      let summary = null;
      if (git) {
        try {
          summary = await gitSummary(full);
        } catch {
          summary = { branch: null, dirty: false, error: true };
        }
      }
      return {
        name,
        path: full,
        isGit: git,
        branch: summary?.branch ?? null,
        dirty: summary?.dirty ?? false,
        lastCommit: summary?.lastCommit ?? null,
        remoteUrl: summary?.remoteUrl ?? null,
      };
    })
  );

  return { root: ROOT, projects };
}

async function projectDetail(name) {
  const full = projectPath(name);
  const stat = await fs.stat(full).catch(() => null);
  if (!stat?.isDirectory()) {
    const err = new Error("Project not found");
    err.status = 404;
    throw err;
  }

  const git = await isGitRepo(full);
  let summary = null;
  if (git) {
    try {
      summary = await gitSummary(full);
    } catch (e) {
      summary = { error: e.message };
    }
  }

  let readme = null;
  for (const candidate of ["README.md", "Readme.md", "readme.md", "README"]) {
    try {
      const text = await fs.readFile(path.join(full, candidate), "utf8");
      readme = { file: candidate, text };
      break;
    } catch {
      /* try next */
    }
  }

  const entries = await fs.readdir(full, { withFileTypes: true });
  const files = entries
    .filter((e) => !e.name.startsWith(".") || e.name === ".gitignore")
    .map((e) => ({
      name: e.name,
      type: e.isDirectory() ? "dir" : "file",
    }))
    .sort((a, b) => {
      if (a.type !== b.type) return a.type === "dir" ? -1 : 1;
      return a.name.localeCompare(b.name);
    });

  return {
    name,
    path: full,
    isGit: git,
    ...summary,
    readme,
    files,
  };
}

function runDetached(command, args) {
  return new Promise((resolve, reject) => {
    const child = spawn(command, args, {
      detached: true,
      stdio: "ignore",
    });
    child.on("error", reject);
    child.unref();
    resolve();
  });
}

app.get("/api/health", (_req, res) => {
  res.json({ ok: true, root: ROOT });
});

app.get("/api/projects", async (_req, res, next) => {
  try {
    res.json(await listProjects());
  } catch (e) {
    next(e);
  }
});

app.get("/api/projects/:name", async (req, res, next) => {
  try {
    res.json(await projectDetail(req.params.name));
  } catch (e) {
    next(e);
  }
});

app.get("/api/projects/:name/git/status", async (req, res, next) => {
  try {
    const full = projectPath(req.params.name);
    if (!(await isGitRepo(full))) {
      return res.status(400).json({ error: "Not a git repository" });
    }
    const git = simpleGit(full);
    const status = await git.status();
    res.json({
      branch: status.current,
      tracking: status.tracking,
      ahead: status.ahead,
      behind: status.behind,
      files: status.files.map((f) => ({ path: f.path, index: f.index, working_dir: f.working_dir })),
      isClean: status.isClean(),
    });
  } catch (e) {
    next(e);
  }
});

app.get("/api/projects/:name/git/branches", async (req, res, next) => {
  try {
    const full = projectPath(req.params.name);
    if (!(await isGitRepo(full))) {
      return res.status(400).json({ error: "Not a git repository" });
    }
    const git = simpleGit(full);
    const summary = await git.branchLocal();
    res.json({
      current: summary.current,
      branches: summary.all,
    });
  } catch (e) {
    next(e);
  }
});

app.post("/api/projects/:name/git/checkout", async (req, res, next) => {
  try {
    const full = projectPath(req.params.name);
    const branch = req.body?.branch;
    if (!branch || typeof branch !== "string") {
      return res.status(400).json({ error: "branch is required" });
    }
    if (!(await isGitRepo(full))) {
      return res.status(400).json({ error: "Not a git repository" });
    }
    const git = simpleGit(full);
    const status = await git.status();
    if (!status.isClean()) {
      return res.status(409).json({
        error: "Working tree is dirty. Commit or stash before switching branches.",
      });
    }
    await git.checkout(branch);
    res.json({ ok: true, branch });
  } catch (e) {
    next(e);
  }
});

app.post("/api/projects/:name/git/fetch", async (req, res, next) => {
  try {
    const full = projectPath(req.params.name);
    if (!(await isGitRepo(full))) {
      return res.status(400).json({ error: "Not a git repository" });
    }
    const git = simpleGit(full);
    await git.fetch();
    const summary = await gitSummary(full);
    res.json({ ok: true, ...summary });
  } catch (e) {
    next(e);
  }
});

app.post("/api/projects/:name/open/vscode", async (req, res, next) => {
  try {
    const full = projectPath(req.params.name);
    await fs.access(full);
    // -n: new window instance for that project
    await runDetached("code", ["-n", full]);
    res.json({ ok: true, opened: "vscode", path: full });
  } catch (e) {
    if (e.code === "ENOENT") {
      e.message =
        "VS Code CLI (`code`) not found. Install it from VS Code: Shell Command: Install 'code' in PATH.";
      e.status = 500;
    }
    next(e);
  }
});

app.post("/api/projects/:name/open/finder", async (req, res, next) => {
  try {
    const full = projectPath(req.params.name);
    await fs.access(full);
    await runDetached("open", [full]);
    res.json({ ok: true, opened: "finder", path: full });
  } catch (e) {
    next(e);
  }
});

app.use((err, _req, res, _next) => {
  const status = err.status || 500;
  res.status(status).json({ error: err.message || "Server error" });
});

if (IS_PROD) {
  const dist = path.join(__dirname, "..", "dist");
  app.use(express.static(dist));
  app.get("*", (_req, res) => {
    res.sendFile(path.join(dist, "index.html"));
  });
  app.listen(3333, "127.0.0.1", () => {
    console.log(`Project Hub (prod) http://127.0.0.1:3333`);
    console.log(`Scanning ${ROOT}`);
  });
} else {
  app.listen(API_PORT, "127.0.0.1", () => {
    console.log(`Project Hub API http://127.0.0.1:${API_PORT}`);
    console.log(`Scanning ${ROOT}`);
  });
}
