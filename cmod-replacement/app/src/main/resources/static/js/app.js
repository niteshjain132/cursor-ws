const SAMPLE_BASE = {
  reportId: "POS591",
  triggers: {
    header: { pattern: "POS591" },
    businessDate: {
      pattern: "BUSINESS\\s+DATE:\\s*(\\d{2}/\\d{2}/\\d{4})",
      group: 1,
    },
    page: { pattern: "PAGE:\\s*(\\d+)", group: 1 },
    firm: {
      pattern:
        "Exch:\\s*(\\S+)\\s+Firm:\\s*(\\d+)\\s+(.+?)\\s+Origin:\\s*\\S+\\s+Position\\s+ACC:\\s*.+?\\s+Profile:\\s*(\\S+)",
      fields: { exchange: 1, firmId: 2, firmName: 3, profile: 4 },
    },
    splitOn: "firmId",
  },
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
  if (format === "PDF") {
    return {
      reportId: "FCM001",
      format: "PDF",
      name: "FCM001 — PDF",
      description:
        "FCM001 split by Firm via triggers{}. Upload as FCM001.CME.yyyyMMdd.ready.pdf",
      inputFilenamePattern: "{reportId}.{exchange}.{yyyyMMdd}.{status}.pdf",
      dateFormat: "MM/dd/yyyy",
      enabled: true,
      triggers: {
        header: { pattern: "FCM001" },
        businessDate: {
          pattern: "AS OF:\\s*(\\d{2}/\\d{2}/\\d{4})",
          group: 1,
          dateFormat: "MM/dd/yyyy",
        },
        page: { pattern: "SHEET:\\s*(\\d+)", group: 1 },
        firm: {
          pattern:
            "MEMBER FIRM\\s+(?<firmId>\\d+)\\s+(?<firmName>.+?)\\s+EXCHANGE\\s+(?<exchange>\\S+)\\s+ACCOUNT TYPE\\s+(?<profile>\\S+)",
          fields: {
            firmId: "firmId",
            firmName: "firmName",
            exchange: "exchange",
            profile: "profile",
          },
          pdfRegion: { x: 30, y: 730, width: 550, height: 40 },
        },
        splitOn: "firmId",
        dataRow: { pattern: "^\\s*\\d{2}/\\d{2}/\\d{4}\\s+" },
      },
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
    if (!document.getElementById("panel-dashboard")?.hidden) {
      refreshDashboard().catch(console.error);
    }
  });
  setTheme(getTheme());
}

const tabs = document.querySelectorAll(".tab");
const panels = {
  dashboard: document.getElementById("panel-dashboard"),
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
    if (id === "dashboard") refreshDashboard();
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
  if (c.triggers) {
    base.triggers = c.triggers;
  } else {
    base.headerPattern = c.headerPattern || "";
    base.businessDatePattern = c.businessDatePattern || "";
    base.pagePattern = c.pagePattern || "";
    base.firmMetadataPattern = c.firmMetadataPattern || "";
  }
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
    tr.classList.add("clickable-row");
    tr.dataset.splitId = s.id;
    tr.tabIndex = 0;
    tr.title = "Click to preview";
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
      <td>
        <div class="row-actions">
          <button type="button" data-action="preview" data-id="${escapeHtml(s.id)}">View</button>
          <a href="/api/splits/${encodeURIComponent(s.id)}/download">Download</a>
        </div>
      </td>
    `;
    tbody.appendChild(tr);
  });
}

document.querySelector("#splits-table tbody").addEventListener("click", (e) => {
  if (e.target.closest("a")) return;
  const previewBtn = e.target.closest("button[data-action='preview']");
  const row = e.target.closest("tr[data-split-id]");
  const id = previewBtn?.dataset.id || row?.dataset.splitId;
  if (id) openPreview(id, 1);
});

document.querySelector("#splits-table tbody").addEventListener("keydown", (e) => {
  if (e.key !== "Enter" && e.key !== " ") return;
  const row = e.target.closest("tr[data-split-id]");
  if (!row) return;
  e.preventDefault();
  openPreview(row.dataset.splitId, 1);
});

/* Preview modal */
const previewState = { id: null, page: 1, totalPages: 1, objectUrl: null };

function closePreview() {
  const modal = document.getElementById("preview-modal");
  modal.hidden = true;
  document.body.classList.remove("modal-open");
  if (previewState.objectUrl) {
    URL.revokeObjectURL(previewState.objectUrl);
    previewState.objectUrl = null;
  }
  previewState.id = null;
}

async function openPreview(id, page) {
  const modal = document.getElementById("preview-modal");
  const textEl = document.getElementById("preview-text");
  const htmlEl = document.getElementById("preview-html");
  const pdfEl = document.getElementById("preview-pdf");
  const errEl = document.getElementById("preview-error");
  const pager = document.getElementById("preview-pager");
  const meta = document.getElementById("preview-meta");
  const title = document.getElementById("preview-title");
  const download = document.getElementById("preview-download");

  textEl.hidden = true;
  htmlEl.hidden = true;
  pdfEl.hidden = true;
  errEl.hidden = true;
  pager.hidden = true;
  textEl.textContent = "";
  htmlEl.removeAttribute("srcdoc");
  pdfEl.removeAttribute("src");

  if (previewState.objectUrl) {
    URL.revokeObjectURL(previewState.objectUrl);
    previewState.objectUrl = null;
  }

  previewState.id = id;
  previewState.page = page || 1;
  modal.hidden = false;
  document.body.classList.add("modal-open");
  download.href = `/api/splits/${encodeURIComponent(id)}/download`;

  try {
    const data = await api(`/api/splits/${encodeURIComponent(id)}/content?page=${previewState.page}`);
    previewState.totalPages = data.totalPages || 1;
    previewState.page = data.page || 1;

    title.textContent = `${data.reportId || "Report"} · firm ${data.firmId || "—"}`;
    meta.textContent = [
      displayFormat(data.sourceFormat),
      `${data.pageCount || 1} page(s) in file`,
      data.gcsPath || "",
    ]
      .filter(Boolean)
      .join(" · ");

    const showPager = !!data.paginated && previewState.totalPages > 1;
    pager.hidden = !showPager;
    document.getElementById("preview-page-label").textContent =
      `Page ${previewState.page} of ${previewState.totalPages}`;
    document.getElementById("preview-prev").disabled = previewState.page <= 1;
    document.getElementById("preview-next").disabled =
      previewState.page >= previewState.totalPages;

    const fmt = String(data.sourceFormat || "").toLowerCase();
    if (fmt === "pdf" || (data.contentType || "").includes("pdf")) {
      const res = await fetch(`/api/splits/${encodeURIComponent(id)}/preview`);
      if (!res.ok) throw new Error("Unable to load PDF preview");
      const blob = await res.blob();
      previewState.objectUrl = URL.createObjectURL(blob);
      pdfEl.src = previewState.objectUrl + (showPager ? `#page=${previewState.page}` : "");
      pdfEl.hidden = false;
    } else if (fmt === "html" || (data.contentType || "").includes("html")) {
      htmlEl.srcdoc = data.content || "";
      htmlEl.hidden = false;
    } else {
      textEl.textContent = data.content || "";
      textEl.hidden = false;
    }
  } catch (err) {
    errEl.hidden = false;
    errEl.textContent = err.message || "Preview failed";
  }
}

document.querySelectorAll("[data-close-preview]").forEach((el) => {
  el.addEventListener("click", closePreview);
});
document.addEventListener("keydown", (e) => {
  if (e.key === "Escape" && !document.getElementById("preview-modal").hidden) {
    closePreview();
  }
});
document.getElementById("preview-prev")?.addEventListener("click", () => {
  if (previewState.id && previewState.page > 1) {
    openPreview(previewState.id, previewState.page - 1);
  }
});
document.getElementById("preview-next")?.addEventListener("click", () => {
  if (previewState.id && previewState.page < previewState.totalPages) {
    openPreview(previewState.id, previewState.page + 1);
  }
});

/* Dashboard */
const dashCharts = { daily: null, volume: null, donut: null, format: null };

function chartTextColor() {
  return getComputedStyle(document.documentElement).getPropertyValue("--text-muted").trim()
    || "#9db0b8";
}

function chartGridColor() {
  return getTheme() === "dark" ? "rgba(255,255,255,0.08)" : "rgba(26,43,50,0.08)";
}

function destroyChart(key) {
  if (dashCharts[key]) {
    dashCharts[key].destroy();
    dashCharts[key] = null;
  }
}

function formatBytes(bytes) {
  const n = Number(bytes) || 0;
  if (n < 1024) return `${n} B`;
  if (n < 1024 * 1024) return `${(n / 1024).toFixed(1)} KB`;
  if (n < 1024 * 1024 * 1024) return `${(n / (1024 * 1024)).toFixed(1)} MB`;
  if (n < 1024 ** 4) return `${(n / 1024 ** 3).toFixed(2)} GB`;
  return `${(n / 1024 ** 4).toFixed(2)} TB`;
}

function formatLatency(ms) {
  const n = Number(ms) || 0;
  if (n < 1000) return `${n} ms`;
  if (n < 60_000) return `${(n / 1000).toFixed(1)}s`;
  const m = Math.floor(n / 60_000);
  const s = Math.round((n % 60_000) / 1000);
  return `${m}m ${s}s`;
}

async function refreshDashboard() {
  const stats = await api("/api/dashboard/stats");

  const statusTitle = document.getElementById("ops-status-title");
  statusTitle.textContent = stats.systemsOperational
    ? "SYSTEMS OPERATIONAL"
    : "SYSTEMS DEGRADED";
  statusTitle.classList.toggle("is-down", !stats.systemsOperational);

  const systemsList = document.getElementById("ops-systems-list");
  systemsList.innerHTML = (stats.systems || [])
    .map((s) => {
      const cls =
        s.status === "UP" ? "" : s.status === "STANDBY" ? "standby" : "down";
      return `<div class="ops-system-row">
        <div>
          <span class="ops-system-name">${escapeHtml(s.name)}</span>
          <span class="ops-system-detail">${escapeHtml(s.detail || "")}</span>
        </div>
        <span class="ops-dot ${cls}" title="${escapeHtml(s.status)}"></span>
      </div>`;
    })
    .join("");

  document.getElementById("ops-jobs-total").textContent = Number(
    stats.jobsTotal || 0
  ).toLocaleString();
  document.getElementById("ops-status-bars").innerHTML = `
    <span class="ops-pill-stat ok">${stats.jobsCompleted} PROCESSED</span>
    <span class="ops-pill-stat warn">${stats.jobsRunning} PENDING</span>
    <span class="ops-pill-stat fail">${stats.jobsFailed} FAILED</span>
  `;

  document.getElementById("ops-volume-total").textContent = formatBytes(
    stats.bytesProcessedTotal
  );
  document.getElementById("ops-latency").textContent = formatLatency(
    stats.avgLatencyMs
  );
  document.getElementById("ops-latency-meta").innerHTML = `
    <div>Success rate <strong>${stats.successRate}%</strong></div>
    <div>Last 24h jobs <strong>${stats.jobsLast24h}</strong> · files <strong>${stats.splitsLast24h}</strong></div>
    <div>Configs <strong>${stats.configsEnabled}/${stats.configsTotal}</strong></div>
  `;

  document.getElementById("ops-fail-count").textContent =
    `${stats.jobsFailed || 0} failed`;
  document.getElementById("ops-splits-chip").textContent =
    `${stats.splitsTotal || 0} files`;
  document.getElementById("ops-pages-records").textContent =
    `${stats.pagesTotal || 0} pages indexed · ${Number(stats.recordsTotal || 0).toLocaleString()} records`;

  renderDailyBar(stats);
  renderVolumeLine(stats);
  renderEngineDonut(stats);
  renderFormatBar(stats);
  renderFailures(stats);
  renderLiveStream(stats);
}

function renderDailyBar(stats) {
  destroyChart("daily");
  const ctx = document.getElementById("chart-daily-bar");
  if (!ctx || typeof Chart === "undefined") return;
  dashCharts.daily = new Chart(ctx, {
    type: "bar",
    data: {
      labels: ["Processed", "Pending", "Failed"],
      datasets: [
        {
          data: [stats.jobsCompleted, stats.jobsRunning, stats.jobsFailed],
          backgroundColor: ["#22c55e", "#eab308", "#ef4444"],
          borderRadius: 6,
          barThickness: 22,
        },
      ],
    },
    options: {
      responsive: true,
      maintainAspectRatio: false,
      plugins: { legend: { display: false } },
      scales: {
        x: {
          ticks: { color: chartTextColor(), font: { size: 10 } },
          grid: { display: false },
        },
        y: {
          beginAtZero: true,
          ticks: { color: chartTextColor(), precision: 0, font: { size: 10 } },
          grid: { color: chartGridColor() },
        },
      },
    },
  });
  ctx.style.height = "110px";
}

function renderVolumeLine(stats) {
  destroyChart("volume");
  const ctx = document.getElementById("chart-volume-line");
  if (!ctx || typeof Chart === "undefined") return;
  const points = stats.volumeLast24h || [];
  dashCharts.volume = new Chart(ctx, {
    type: "line",
    data: {
      labels: points.map((p) => p.hour),
      datasets: [
        {
          data: points.map((p) => p.bytes),
          borderColor: "#38bdf8",
          backgroundColor: "rgba(56, 189, 248, 0.18)",
          fill: true,
          tension: 0.35,
          pointRadius: 0,
          borderWidth: 2,
        },
      ],
    },
    options: {
      responsive: true,
      maintainAspectRatio: false,
      plugins: { legend: { display: false } },
      scales: {
        x: {
          ticks: {
            color: chartTextColor(),
            font: { size: 9 },
            maxRotation: 0,
            autoSkip: true,
            maxTicksLimit: 6,
          },
          grid: { display: false },
        },
        y: {
          beginAtZero: true,
          ticks: {
            color: chartTextColor(),
            font: { size: 9 },
            callback: (v) => formatBytes(v),
          },
          grid: { color: chartGridColor() },
        },
      },
    },
  });
}

function renderEngineDonut(stats) {
  destroyChart("donut");
  const ctx = document.getElementById("chart-engine-donut");
  if (!ctx || typeof Chart === "undefined") return;
  const mix = stats.engineMix || [];
  dashCharts.donut = new Chart(ctx, {
    type: "doughnut",
    data: {
      labels: mix.map((m) => m.name),
      datasets: [
        {
          data: mix.map((m) => m.count),
          backgroundColor: ["#14b8a6", "#38bdf8"],
          borderWidth: 0,
          hoverOffset: 4,
        },
      ],
    },
    options: {
      responsive: true,
      cutout: "62%",
      plugins: {
        legend: {
          position: "bottom",
          labels: {
            color: chartTextColor(),
            boxWidth: 10,
            font: { size: 11 },
          },
        },
      },
    },
  });
}

function renderFormatBar(stats) {
  destroyChart("format");
  const ctx = document.getElementById("chart-format-bar");
  if (!ctx || typeof Chart === "undefined") return;
  const items = stats.splitsByFormat || [];
  const colors = {
    csv: "#22c55e",
    text: "#14b8a6",
    html: "#38bdf8",
    pdf: "#0ea5e9",
  };
  dashCharts.format = new Chart(ctx, {
    type: "bar",
    data: {
      labels: items.map((i) => i.name),
      datasets: [
        {
          data: items.map((i) => i.count),
          backgroundColor: items.map(
            (i) => colors[String(i.name).toLowerCase()] || "#2dd4bf"
          ),
          borderRadius: 6,
          barThickness: 18,
        },
      ],
    },
    options: {
      indexAxis: "y",
      responsive: true,
      maintainAspectRatio: false,
      plugins: { legend: { display: false } },
      scales: {
        x: {
          beginAtZero: true,
          ticks: { color: chartTextColor(), precision: 0, font: { size: 10 } },
          grid: { color: chartGridColor() },
        },
        y: {
          ticks: { color: chartTextColor(), font: { size: 11 } },
          grid: { display: false },
        },
      },
    },
  });
}

function renderFailures(stats) {
  const tbody = document.querySelector("#dash-failures-table tbody");
  const empty = document.getElementById("dash-failures-empty");
  tbody.innerHTML = "";
  const fails = stats.recentFailures || [];
  empty.hidden = fails.length > 0;
  fails.forEach((j) => {
    const tr = document.createElement("tr");
    const msg = j.message || "";
    const msgShort = msg.length > 64 ? msg.slice(0, 61) + "…" : msg;
    tr.innerHTML = `
      <td>${j.finishedAt ? new Date(j.finishedAt).toLocaleString() : ""}</td>
      <td>${escapeHtml(j.reportId || "")}</td>
      <td><code>${escapeHtml(j.sourceFileName || "")}</code></td>
      <td title="${escapeHtml(msg)}">${escapeHtml(msgShort)}</td>
      <td><span class="status-pill pill-warn">FAILED</span></td>
    `;
    tbody.appendChild(tr);
  });
}

function renderLiveStream(stats) {
  const list = document.getElementById("ops-live-stream");
  const empty = document.getElementById("dash-jobs-empty");
  const jobs = stats.recentJobs || [];
  empty.hidden = jobs.length > 0;
  list.innerHTML = jobs
    .map((j) => {
      const prog =
        j.status === "COMPLETED" ? "" : j.status === "FAILED" ? "fail" : "run";
      const time = j.startedAt
        ? new Date(j.startedAt).toLocaleTimeString([], {
            hour: "2-digit",
            minute: "2-digit",
            second: "2-digit",
          })
        : "";
      return `<li class="ops-stream-item">
        <span class="ops-stream-time">${escapeHtml(time)}</span>
        <div class="ops-stream-main">
          <p class="ops-stream-title">${escapeHtml(j.reportId || "—")} · ${escapeHtml(j.sourceFileName || "")}</p>
          <p class="ops-stream-sub">${escapeHtml(j.status || "")}${j.splitCount ? ` · ${j.splitCount} split(s)` : ""}${j.durationMs != null ? ` · ${formatLatency(j.durationMs)}` : ""}</p>
        </div>
        <div class="ops-stream-right">
          <span class="ops-stream-size">${formatBytes(j.sourceBytes || 0)}</span>
          <div class="ops-progress ${prog}"><span></span></div>
        </div>
      </li>`;
    })
    .join("");
}

document.getElementById("refresh-dashboard")?.addEventListener("click", () => {
  refreshDashboard().catch(console.error);
});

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

refreshDashboard().catch(console.error);
refreshConfigs().catch(console.error);
document.getElementById("config-json").value = JSON.stringify(sampleConfigFor("TEXT"), null, 2);
