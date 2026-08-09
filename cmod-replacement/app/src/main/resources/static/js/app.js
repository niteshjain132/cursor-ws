const SAMPLE_BASE = {
  reportId: "POS591",
  headerPattern: "POS591",
  businessDatePattern: "BUSINESS\\s+DATE:\\s*(\\d{2}/\\d{2}/\\d{4})",
  pagePattern: "PAGE:\\s*(\\d+)",
  firmMetadataPattern:
    "Exch:\\s*(\\S+)\\s+Firm:\\s*(\\d+)\\s+(.+?)\\s+Origin:\\s*\\S+\\s+Position\\s+ACC:\\s*.+?\\s+Profile:\\s*(\\S+)",
  dateFormat: "MM/dd/yyyy",
  enabled: true,
};

function sampleConfigFor(format) {
  if (format === "CSV") {
    return {
      reportId: "POS591",
      format: "CSV",
      name: "POS591 — CSV",
      description:
        "CME POS591 clearing report onboarded for CSV only. Split by firm_id column.",
      splitColumnName: "firm_id",
      outputSplitFilenamePattern:
        "{reportId}/{yyyy}/{MM}/{dd}/split/{reportId}.[firm_id].yyyyMMdd",
      enabled: true,
    };
  }
  return {
    ...SAMPLE_BASE,
    format,
    name: `POS591 — ${format}`,
    description: `CME POS591 clearing report onboarded for ${format} only. Other formats need their own config.`,
  };
}

/* Theme */
const themeToggle = document.getElementById("theme-toggle");

function getTheme() {
  return document.documentElement.getAttribute("data-theme") === "dark" ? "dark" : "light";
}

function setTheme(theme) {
  const next = theme === "dark" ? "dark" : "light";
  document.documentElement.setAttribute("data-theme", next);
  try {
    localStorage.setItem("cmod-theme", next);
  } catch (_) {
    /* ignore */
  }
  if (themeToggle) {
    themeToggle.setAttribute(
      "aria-label",
      next === "dark" ? "Switch to light theme" : "Switch to dark theme"
    );
  }
}

if (themeToggle) {
  themeToggle.addEventListener("click", () => {
    setTheme(getTheme() === "dark" ? "light" : "dark");
  });
  setTheme(getTheme());
}

const tabs = document.querySelectorAll(".tab");
const panels = {
  onboard: document.getElementById("panel-onboard"),
  upload: document.getElementById("panel-upload"),
  splits: document.getElementById("panel-splits"),
};

tabs.forEach((tab) => {
  tab.addEventListener("click", () => {
    const id = tab.dataset.tab;
    tabs.forEach((t) => {
      t.classList.toggle("active", t === tab);
      t.setAttribute("aria-selected", t === tab ? "true" : "false");
    });
    Object.entries(panels).forEach(([key, panel]) => {
      const active = key === id;
      panel.classList.toggle("active", active);
      panel.hidden = !active;
    });
    if (id === "onboard") refreshConfigs();
    if (id === "upload") populateReportSelect();
    if (id === "splits") refreshSplits();
  });
});

function showStatus(el, message, type) {
  el.hidden = false;
  el.className = `status ${type || ""}`;
  el.textContent = message;
}

async function api(path, options = {}) {
  const res = await fetch(path, options);
  const text = await res.text();
  let body = null;
  try {
    body = text ? JSON.parse(text) : null;
  } catch {
    body = text;
  }
  if (!res.ok) {
    const msg = body && body.message ? body.message : res.statusText;
    throw new Error(msg || "Request failed");
  }
  return body;
}

async function refreshConfigs() {
  const configs = await api("/api/configs");
  const tbody = document.querySelector("#configs-table tbody");
  tbody.innerHTML = "";
  configs
    .slice()
    .sort((a, b) => {
      const r = String(a.reportId).localeCompare(String(b.reportId));
      return r !== 0 ? r : String(a.format).localeCompare(String(b.format));
    })
    .forEach((c) => {
      const tr = document.createElement("tr");
      tr.innerHTML = `
      <td>${escapeHtml(c.reportId)}</td>
      <td><span class="format-badge">${escapeHtml(c.format || "")}</span></td>
      <td>${escapeHtml(c.name || "")}</td>
      <td>${c.enabled ? "yes" : "no"}</td>
      <td>${c.updatedAt ? new Date(c.updatedAt).toLocaleString() : ""}</td>
    `;
      tbody.appendChild(tr);
    });
}

async function populateReportSelect() {
  const configs = await api("/api/configs");
  const select = document.getElementById("upload-report-id");
  select.innerHTML = "";
  configs
    .filter((c) => c.enabled)
    .sort((a, b) => {
      const r = String(a.reportId).localeCompare(String(b.reportId));
      return r !== 0 ? r : String(a.format).localeCompare(String(b.format));
    })
    .forEach((c) => {
      const opt = document.createElement("option");
      opt.value = `${c.reportId}::${c.format}`;
      opt.textContent = `${c.reportId} · ${c.format} — ${c.name || c.reportId}`;
      select.appendChild(opt);
    });
}

document.getElementById("load-sample-config").addEventListener("click", () => {
  const format = document.getElementById("sample-format").value || "TEXT";
  document.getElementById("config-json").value = JSON.stringify(sampleConfigFor(format), null, 2);
});

document.getElementById("config-file").addEventListener("change", async (e) => {
  const file = e.target.files?.[0];
  if (!file) return;
  document.getElementById("config-json").value = await file.text();
});

document.getElementById("config-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  const status = document.getElementById("config-status");
  try {
    const raw = document.getElementById("config-json").value.trim();
    if (!raw) throw new Error("Paste or load a JSON configuration first");
    const parsed = JSON.parse(raw);
    if (!parsed.format) {
      throw new Error("Config must include a single \"format\": TEXT | HTML | PDF | CSV");
    }
    if (Array.isArray(parsed.supportedFormats)) {
      throw new Error(
        "supportedFormats is no longer allowed. Use a single \"format\" field — one config per format."
      );
    }
    const saved = await api("/api/configs", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(parsed),
    });
    showStatus(
      status,
      `Saved configuration for ${saved.reportId} / ${saved.format}`,
      "ok"
    );
    await refreshConfigs();
  } catch (err) {
    showStatus(status, err.message, "error");
  }
});

document.getElementById("upload-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  const status = document.getElementById("upload-status");
  const result = document.getElementById("upload-result");
  result.hidden = true;
  try {
    const mode = document.getElementById("upload-mode")?.value || "ready";
    const file = document.getElementById("upload-file").files?.[0];
    if (!file) throw new Error("Choose a report file to upload");
    const form = new FormData();
    form.append("file", file);

    let url = "/api/ingest/ready";
    if (mode === "classic") {
      const selected = document.getElementById("upload-report-id").value;
      if (!selected || !selected.includes("::")) {
        throw new Error("Select an onboarded report ID + format");
      }
      const [reportId, format] = selected.split("::");
      url = `/api/ingest?reportId=${encodeURIComponent(reportId)}&format=${encodeURIComponent(format)}`;
    }

    const job = await api(url, { method: "POST", body: form });
    showStatus(
      status,
      `Job ${job.status}: ${job.message || ""} (${job.splitCount} split file(s))`,
      job.status === "COMPLETED" ? "ok" : "error"
    );
    result.hidden = false;
    result.innerHTML = `
      <p><strong>Job</strong> ${escapeHtml(job.id)}</p>
      <p><strong>Source</strong> ${escapeHtml(job.sourceFileName || "")}</p>
      <ul>
        ${(job.splits || [])
          .map(
            (s) =>
              `<li>Firm ${escapeHtml(s.firmId)} ${escapeHtml(s.firmName || "")} →
               <a href="/api/splits/${encodeURIComponent(s.id)}/download">download</a>
               · <code>${escapeHtml(s.gcsPath)}</code></li>`
          )
          .join("")}
      </ul>
    `;
  } catch (err) {
    showStatus(status, err.message, "error");
  }
});

function syncUploadMode() {
  const mode = document.getElementById("upload-mode")?.value || "ready";
  const wrap = document.getElementById("upload-config-wrap");
  const select = document.getElementById("upload-report-id");
  if (!wrap || !select) return;
  const classic = mode === "classic";
  wrap.hidden = !classic;
  select.required = classic;
}
document.getElementById("upload-mode")?.addEventListener("change", syncUploadMode);
syncUploadMode();

document.getElementById("filter-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  await refreshSplits();
});

document.getElementById("clear-filters").addEventListener("click", async () => {
  document.getElementById("filter-report-id").value = "";
  document.getElementById("filter-format").value = "";
  document.getElementById("filter-firm-id").value = "";
  document.getElementById("filter-exchange").value = "";
  document.getElementById("filter-business-date").value = "";
  await refreshSplits();
});

async function refreshSplits() {
  const params = new URLSearchParams();
  const reportId = document.getElementById("filter-report-id").value.trim();
  const format = document.getElementById("filter-format").value.trim();
  const firmId = document.getElementById("filter-firm-id").value.trim();
  const exchange = document.getElementById("filter-exchange").value.trim();
  const businessDate = document.getElementById("filter-business-date").value;
  if (reportId) params.set("reportId", reportId);
  if (format) params.set("format", format);
  if (firmId) params.set("firmId", firmId);
  if (exchange) params.set("exchange", exchange);
  if (businessDate) params.set("businessDate", businessDate);

  const splits = await api(`/api/splits?${params.toString()}`);
  const tbody = document.querySelector("#splits-table tbody");
  const empty = document.getElementById("splits-empty");
  tbody.innerHTML = "";
  empty.hidden = splits.length > 0;
  splits.forEach((s) => {
    const tr = document.createElement("tr");
    const gcs = s.gcsPath || "";
    const gcsShort = gcs.length > 48 ? gcs.slice(0, 45) + "…" : gcs;
    const formatLabel = displayFormat(s.sourceFormat, s.gcsPath, s.sourceFileName);
    tr.innerHTML = `
      <td>${escapeHtml(s.reportId)}</td>
      <td><span class="format-badge">${escapeHtml(formatLabel)}</span></td>
      <td>${escapeHtml(s.firmId || "")}</td>
      <td>${escapeHtml(s.firmName || "")}</td>
      <td>${escapeHtml(s.exchange || "")}</td>
      <td>${escapeHtml(s.businessDate || "")}</td>
      <td>${s.pageCount ?? ""}</td>
      <td>${s.recordCount ?? ""}</td>
      <td><code title="${escapeHtml(gcs)}">${escapeHtml(gcsShort)}</code></td>
      <td><a href="/api/splits/${encodeURIComponent(s.id)}/download">Download</a></td>
    `;
    tbody.appendChild(tr);
  });
}

function displayFormat(sourceFormat, gcsPath, sourceFileName) {
  const raw = (sourceFormat || "").trim().toUpperCase();
  if (raw === "TEXT" || raw === "TXT") return "text";
  if (raw === "HTML" || raw === "HTM") return "html";
  if (raw === "PDF") return "pdf";
  if (raw === "CSV") return "csv";
  const path = `${gcsPath || ""} ${sourceFileName || ""}`.toLowerCase();
  if (path.includes(".html") || path.includes("/html/")) return "html";
  if (path.includes(".pdf") || path.includes("/pdf/")) return "pdf";
  if (path.includes(".csv") || path.includes("/csv/")) return "csv";
  if (path.includes(".txt") || path.includes("/text/")) return "text";
  return "text";
}

function escapeHtml(value) {
  return String(value)
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;");
}

refreshConfigs().catch(console.error);
document.getElementById("config-json").value = JSON.stringify(sampleConfigFor("TEXT"), null, 2);
