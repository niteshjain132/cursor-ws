import { useCallback, useEffect, useMemo, useState } from "react";
import * as api from "./api.js";

function Toast({ toast, onClose }) {
  useEffect(() => {
    if (!toast) return;
    const t = setTimeout(onClose, 3200);
    return () => clearTimeout(t);
  }, [toast, onClose]);
  if (!toast) return null;
  return (
    <div className={`toast ${toast.type}`} role="status">
      {toast.message}
    </div>
  );
}

export default function App() {
  const [root, setRoot] = useState("");
  const [projects, setProjects] = useState([]);
  const [selected, setSelected] = useState(null);
  const [detail, setDetail] = useState(null);
  const [branches, setBranches] = useState([]);
  const [currentBranch, setCurrentBranch] = useState("");
  const [status, setStatus] = useState(null);
  const [query, setQuery] = useState("");
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [toast, setToast] = useState(null);

  const notify = useCallback((message, type = "ok") => {
    setToast({ message, type });
  }, []);

  const loadProjects = useCallback(async () => {
    setLoading(true);
    try {
      const data = await api.listProjects();
      setRoot(data.root);
      setProjects(data.projects);
      return data.projects;
    } catch (e) {
      notify(e.message, "error");
      return [];
    } finally {
      setLoading(false);
    }
  }, [notify]);

  const loadDetail = useCallback(
    async (name) => {
      if (!name) {
        setDetail(null);
        setBranches([]);
        setCurrentBranch("");
        setStatus(null);
        return;
      }
      try {
        const d = await api.getProject(name);
        setDetail(d);
        if (d.isGit) {
          const [b, s] = await Promise.all([
            api.getBranches(name),
            api.getStatus(name),
          ]);
          setBranches(b.branches || []);
          setCurrentBranch(b.current || d.branch || "");
          setStatus(s);
        } else {
          setBranches([]);
          setCurrentBranch("");
          setStatus(null);
        }
      } catch (e) {
        notify(e.message, "error");
      }
    },
    [notify]
  );

  useEffect(() => {
    loadProjects().then((list) => {
      if (list.length && !selected) {
        setSelected(list[0].name);
      }
    });
  }, []); // eslint-disable-line react-hooks/exhaustive-deps

  useEffect(() => {
    loadDetail(selected);
  }, [selected, loadDetail]);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return projects;
    return projects.filter((p) => p.name.toLowerCase().includes(q));
  }, [projects, query]);

  async function refreshAll() {
    const list = await loadProjects();
    if (selected) {
      await loadDetail(selected);
    } else if (list[0]) {
      setSelected(list[0].name);
    }
    notify("Refreshed projects");
  }

  async function onOpen(name, e) {
    e?.stopPropagation();
    setBusy(true);
    try {
      await api.openVscode(name);
      notify(`Opened ${name} in VS Code`);
    } catch (err) {
      notify(err.message, "error");
    } finally {
      setBusy(false);
    }
  }

  async function onReveal(name, e) {
    e?.stopPropagation();
    setBusy(true);
    try {
      await api.openFinder(name);
      notify(`Revealed ${name} in Finder`);
    } catch (err) {
      notify(err.message, "error");
    } finally {
      setBusy(false);
    }
  }

  async function onCheckout(branch) {
    if (!selected || !branch || branch === currentBranch) return;
    setBusy(true);
    try {
      await api.checkout(selected, branch);
      setCurrentBranch(branch);
      await loadProjects();
      await loadDetail(selected);
      notify(`Switched to ${branch}`);
    } catch (err) {
      notify(err.message, "error");
    } finally {
      setBusy(false);
    }
  }

  async function onFetch() {
    if (!selected) return;
    setBusy(true);
    try {
      await api.fetchRemote(selected);
      await loadDetail(selected);
      await loadProjects();
      notify("Fetch complete");
    } catch (err) {
      notify(err.message, "error");
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="app">
      <header className="toolbar">
        <div className="brand">
          Project <span>Hub</span>
        </div>

        <label>
          Project
          <select
            value={selected || ""}
            onChange={(e) => setSelected(e.target.value || null)}
            disabled={!projects.length}
          >
            {!projects.length && <option value="">No projects</option>}
            {projects.map((p) => (
              <option key={p.name} value={p.name}>
                {p.name}
              </option>
            ))}
          </select>
        </label>

        <label>
          Branch
          <select
            value={currentBranch || ""}
            onChange={(e) => onCheckout(e.target.value)}
            disabled={!detail?.isGit || busy || branches.length === 0}
          >
            {!detail?.isGit && <option value="">—</option>}
            {branches.map((b) => (
              <option key={b} value={b}>
                {b}
              </option>
            ))}
          </select>
        </label>

        <div className="spacer" />

        <button type="button" className="btn" onClick={refreshAll} disabled={busy}>
          Refresh
        </button>
        <button
          type="button"
          className="btn primary"
          disabled={!selected || busy}
          onClick={() => onOpen(selected)}
        >
          Open in VS Code
        </button>
      </header>

      <div className="workspace">
        <aside className="panel left">
          <div className="panel-head">
            <span>Projects</span>
            <span>{filtered.length}</span>
          </div>
          <input
            className="search"
            placeholder="Filter…"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
          {loading ? (
            <p className="empty">Scanning…</p>
          ) : (
            <ul className="project-list">
              {filtered.map((p) => (
                <li
                  key={p.name}
                  className={`project-item ${selected === p.name ? "active" : ""}`}
                  onClick={() => setSelected(p.name)}
                >
                  <div className="project-row">
                    <span className="project-name">{p.name}</span>
                    <div className="badges">
                      {p.isGit ? (
                        <span className="badge git" title="Git branch">
                          {p.branch || "git"}
                        </span>
                      ) : (
                        <span className="badge plain">local</span>
                      )}
                      {p.dirty && <span className="badge dirty">dirty</span>}
                    </div>
                  </div>
                  <div className="item-actions">
                    <button
                      type="button"
                      className="btn primary"
                      disabled={busy}
                      onClick={(e) => onOpen(p.name, e)}
                    >
                      Open
                    </button>
                    <button
                      type="button"
                      className="btn"
                      disabled={busy}
                      onClick={(e) => onReveal(p.name, e)}
                    >
                      Reveal
                    </button>
                  </div>
                </li>
              ))}
              {!filtered.length && <p className="empty">No matching projects</p>}
            </ul>
          )}
        </aside>

        <main className="panel center">
          <div className="panel-head">
            <span>Overview</span>
            <span>{detail?.name || "—"}</span>
          </div>
          {!detail ? (
            <p className="empty">Select a project</p>
          ) : (
            <div className="body">
              <dl className="meta-grid">
                <div className="meta-row">
                  <dt>Path</dt>
                  <dd>{detail.path}</dd>
                </div>
                <div className="meta-row">
                  <dt>Git</dt>
                  <dd>{detail.isGit ? "yes" : "no"}</dd>
                </div>
                {detail.isGit && (
                  <>
                    <div className="meta-row">
                      <dt>Branch</dt>
                      <dd>{detail.branch || "—"}</dd>
                    </div>
                    <div className="meta-row">
                      <dt>Remote</dt>
                      <dd>{detail.remoteUrl || "—"}</dd>
                    </div>
                    <div className="meta-row">
                      <dt>Last commit</dt>
                      <dd>
                        {detail.lastCommit
                          ? `${detail.lastCommit.hash} — ${detail.lastCommit.message}`
                          : "—"}
                      </dd>
                    </div>
                  </>
                )}
              </dl>

              {detail.readme && (
                <>
                  <h2 className="section">{detail.readme.file}</h2>
                  <pre className="readme">{detail.readme.text}</pre>
                </>
              )}

              <h2 className="section">Top level</h2>
              <ul className="file-list">
                {detail.files?.map((f) => (
                  <li key={f.name}>
                    <span className={f.type}>{f.type === "dir" ? "dir" : "file"}</span>
                    <span>{f.name}</span>
                  </li>
                ))}
              </ul>
            </div>
          )}
        </main>

        <aside className="panel right">
          <div className="panel-head">
            <span>Git</span>
            <span>{detail?.isGit ? currentBranch || "—" : "n/a"}</span>
          </div>
          {!detail ? (
            <p className="empty">Select a project</p>
          ) : !detail.isGit ? (
            <p className="empty">Not a git repository. Use Open / Reveal from the left.</p>
          ) : (
            <div className="body">
              <div className="actions">
                <button type="button" className="btn" disabled={busy} onClick={onFetch}>
                  Fetch
                </button>
                <button
                  type="button"
                  className="btn primary"
                  disabled={busy}
                  onClick={() => onOpen(selected)}
                >
                  Open
                </button>
                <button
                  type="button"
                  className="btn"
                  disabled={busy}
                  onClick={() => onReveal(selected)}
                >
                  Reveal
                </button>
              </div>

              <h2 className="section">Branches</h2>
              <ul className="file-list" style={{ marginBottom: "1.25rem" }}>
                {branches.map((b) => (
                  <li key={b}>
                    <button
                      type="button"
                      className="btn"
                      style={{
                        width: "100%",
                        textAlign: "left",
                        borderColor: b === currentBranch ? "rgba(61,156,240,0.5)" : undefined,
                        background: b === currentBranch ? "var(--accent-dim)" : undefined,
                      }}
                      disabled={busy || b === currentBranch}
                      onClick={() => onCheckout(b)}
                    >
                      {b === currentBranch ? `● ${b}` : b}
                    </button>
                  </li>
                ))}
              </ul>

              <h2 className="section">
                Status {status?.isClean ? "(clean)" : `(${status?.files?.length || 0})`}
              </h2>
              {status?.isClean ? (
                <p className="empty" style={{ padding: 0 }}>
                  Working tree clean
                </p>
              ) : (
                <ul className="status-list">
                  {status?.files?.map((f) => {
                    const code = (f.working_dir || f.index || "?").trim() || "?";
                    return (
                      <li key={f.path}>
                        <span className={code}>{code}</span>
                        <span>{f.path}</span>
                      </li>
                    );
                  })}
                </ul>
              )}
            </div>
          )}
        </aside>
      </div>

      <footer className="footer">root: {root || "…"} · localhost only</footer>
      <Toast toast={toast} onClose={() => setToast(null)} />
    </div>
  );
}
