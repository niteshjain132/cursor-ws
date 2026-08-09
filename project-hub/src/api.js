async function api(path, options = {}) {
  const res = await fetch(`/api${path}`, {
    headers: { "Content-Type": "application/json", ...(options.headers || {}) },
    ...options,
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.error || `Request failed (${res.status})`);
  }
  return data;
}

export function listProjects() {
  return api("/projects");
}

export function getProject(name) {
  return api(`/projects/${encodeURIComponent(name)}`);
}

export function getBranches(name) {
  return api(`/projects/${encodeURIComponent(name)}/git/branches`);
}

export function getStatus(name) {
  return api(`/projects/${encodeURIComponent(name)}/git/status`);
}

export function checkout(name, branch) {
  return api(`/projects/${encodeURIComponent(name)}/git/checkout`, {
    method: "POST",
    body: JSON.stringify({ branch }),
  });
}

export function fetchRemote(name) {
  return api(`/projects/${encodeURIComponent(name)}/git/fetch`, {
    method: "POST",
    body: "{}",
  });
}

export function openVscode(name) {
  return api(`/projects/${encodeURIComponent(name)}/open/vscode`, {
    method: "POST",
    body: "{}",
  });
}

export function openFinder(name) {
  return api(`/projects/${encodeURIComponent(name)}/open/finder`, {
    method: "POST",
    body: "{}",
  });
}
