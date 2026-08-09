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
      inputFilenamePattern: "{reportId}.{exchange}.{yyyyMMdd}.{status}",
      outputSplitFilenamePattern: "{reportId}.[firm_id].yyyyMMdd",
      enabled: true,
    };
  }
  return {
    ...SAMPLE_BASE,
    format,
    name: `POS591 — ${format}`,
    description: `CME POS591 clearing report onboarded for ${format} only. Other formats need their own config.`,
    inputFilenamePattern: "{reportId}.{exchange}.{yyyyMMdd}.{status}",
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

let editingConfigKey = null; // "reportId::format" while editing
let cachedConfigs = [];

function configToEditableJson(c) {
  const format = String(c.format || "").toUpperCase();
  const base = {
    reportId: c.reportId,
    format,
    name: c.name || "",
    description: c.description || "",
    inputFilenamePattern:
      c.inputFilenamePattern || "{reportId}.{exchange}.{yyyyMMdd}.{status}",
    enabled: c.enabled !== false,
  };
  if (format === "CSV") {
    base.splitColumnName = c.splitColumnName || "firm_id";
    if (c.outputSplitFilenamePattern) {
      base.outputSplitFilenamePattern = c.outputSplitFilenamePattern;
    }
    return base;
  }
  base.headerPattern = c.headerPattern || "";
  base.businessDatePattern = c.businessDatePattern || "";
  base.pagePattern = c.pagePattern || "";
  base.firmMetadataPattern = c.firmMetadataPattern || "";
  base.dateFormat = c.dateFormat || "MM/dd/yyyy";
  return base;
}

function setConfigEditMode(config) {
  const banner = document.getElementById("config-edit-banner");
  const cancel = document.getElementById("cancel-config-edit");
  const saveBtn = document.getElementById("save-config-btn");
  if (!config) {
    editingConfigKey = null;
    if (banner) {
      banner.hidden = true;
      banner.textContent = "";
    }
    if (cancel) cancel.hidden = true;
    if (saveBtn) saveBtn.textContent = "Save configuration";
    return;
  }
  editingConfigKey = `${config.reportId}::${config.format}`;
  document.getElementById("config-json").value = JSON.stringify(
    configToEditableJson(config),
    null,
    2
  );
  if (banner) {
    banner.hidden = false;
    banner.textContent = `Editing ${config.reportId} / ${config.format}. Save to update this configuration.`;
  }
  if (cancel) cancel.hidden = false;
  if (saveBtn) saveBtn.textContent = "Update configuration";
  document.getElementById("config-json").scrollIntoView({ behavior: "smooth", block: "center" });
  document.getElementById("config-json").focus();
}

async function refreshConfigs() {
  const configs = await api("/api/configs");
  cachedConfigs = configs;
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
      const key = `${c.reportId}::${c.format}`;
      tr.dataset.configKey = key;
      if (editingConfigKey === key) {
        tr.classList.add("editing-row");
      }
      tr.innerHTML = `
      <td>${escapeHtml(c.reportId)}</td>
      <td><span class="format-badge">${escapeHtml(c.format || "")}</span></td>
      <td>${escapeHtml(c.name || "")}</td>
      <td>${c.enabled ? "yes" : "no"}</td>
      <td>${c.updatedAt ? new Date(c.updatedAt).toLocaleString() : ""}</td>
      <td>
        <div class="row-actions">
          <button type="button" data-action="edit" data-key="${escapeHtml(key)}">Edit</button>
          <button type="button" class="danger" data-action="delete" data-key="${escapeHtml(key)}">Delete</button>
        </div>
      </td>
    `;
      tbody.appendChild(tr);
    });
}

document.querySelector("#configs-table tbody").addEventListener("click", async (e) => {
  const btn = e.target.closest("button[data-action]");
  if (!btn) return;
  const key = btn.dataset.key || "";
  const [reportId, format] = key.split("::");
  const config = cachedConfigs.find(
    (c) => c.reportId === reportId && String(c.format).toUpperCase() === String(format).toUpperCase()
  );
  const status = document.getElementById("config-status");

  if (btn.dataset.action === "edit") {
    if (!config) {
      showStatus(status, "Configuration not found", "error");
      return;
    }
    setConfigEditMode(config);
    showStatus(status, `Loaded ${reportId} / ${format} for editing`, "ok");
    return;
  }

  if (btn.dataset.action === "delete") {
    if (!reportId || !format) return;
    const ok = window.confirm(`Delete configuration ${reportId} / ${format}?`);
    if (!ok) return;
    try {
      await api(`/api/configs/${encodeURIComponent(reportId)}/${encodeURIComponent(format)}`, {
        method: "DELETE",
      });
      if (editingConfigKey === key) {
        setConfigEditMode(null);
      }
      showStatus(status, `Deleted ${reportId} / ${format}`, "ok");
      await refreshConfigs();
      await populateReportSelect();
    } catch (err) {
      showStatus(status, err.message, "error");
    }
  }
});

document.getElementById("cancel-config-edit")?.addEventListener("click", () => {
  setConfigEditMode(null);
  const format = document.getElementById("sample-format").value || "TEXT";
  document.getElementById("config-json").value = JSON.stringify(sampleConfigFor(format), null, 2);
  showStatus(document.getElementById("config-status"), "Edit cancelled", "ok");
});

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
  setConfigEditMode(null);
  const format = document.getElementById("sample-format").value || "TEXT";
  document.getElementById("config-json").value = JSON.stringify(sampleConfigFor(format), null, 2);
});

document.getElementById("config-file").addEventListener("change", async (e) => {
  const file = e.target.files?.[0];
  if (!file) return;
  setConfigEditMode(null);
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
    const wasEdit =
      editingConfigKey === `${saved.reportId}::${saved.format}` || editingConfigKey != null;
    setConfigEditMode(null);
    showStatus(
      status,
      wasEdit
        ? `Updated configuration for ${saved.reportId} / ${saved.format}`
        : `Saved configuration for ${saved.reportId} / ${saved.format}`,
      "ok"
    );
    await refreshConfigs();
    await populateReportSelect();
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
