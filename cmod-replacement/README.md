# CMOD Replacement

Custom streaming replacement for IBM CMOD.

**Stack:** Spring Boot **Java 21 + Project Loom**, H2 metadata DB, GCS object storage (`gs://` URIs; local emulator by default), optional **Python sidecar** for HTML/PDF text extraction.

Onboard report definitions as JSON (**one `(reportId, format)` pair per config**), upload clearing reports (**TEXT / HTML / PDF / CSV**), stream-split by firm, store **split metadata in the database**, store **split objects in GCS**, and browse/download from the Navigator UI.

---

## Table of contents

1. [Architecture](#architecture)
2. [Sequence diagrams](#sequence-diagrams)
3. [Report onboarding model](#report-onboarding-model)
4. [Parser pipeline by format](#parser-pipeline-by-format)
5. [Prerequisites](#prerequisites)
6. [Build](#build)
7. [Start the application](#start-the-application)
8. [Verify with the UI](#verify-with-the-ui)
9. [API reference](#api-reference)
10. [Project layout](#project-layout)
11. [Tests](#tests)
12. [Further docs](#further-docs)

---

## Architecture

```mermaid
flowchart TB
  subgraph Client["Browser — Navigator UI"]
    UI["Onboard · Upload · Processed files<br/>Format column + filters<br/>Light / Dark"]
  end

  subgraph Spring["Spring Boot Java 21 + Project Loom :8080"]
    API["REST<br/>/api/configs · /api/ingest · /api/splits"]
    VT["Virtual threads<br/>ingest + sidecar I/O"]
    CFG["ReportConfigService"]
    ING["ReportIngestService"]
    SPL["SplitFileService"]
    PARSE["ReportSplitRunner"]
    SM["StreamingReportSplitter"]
    CSVS["CsvFirmSplitter"]
    SIDECLI["PythonSidecarClient"]
    GCSABS["ObjectStorage<br/>gs:// URIs"]
  end

  subgraph Sidecar["Python sidecar :8091"]
    PY["FastAPI /extract<br/>BeautifulSoup + pypdf"]
  end

  subgraph Data["Persistence"]
    H2[("H2 DB<br/>configs · jobs · split_files metadata<br/>includes sourceFormat + gcsPath")]
    GCS["GCS bucket<br/>local emulator: data/gcs/...<br/>or real GCP"]
  end

  UI --> API
  API --> CFG & ING & SPL
  ING --> VT
  VT --> PARSE
  PARSE -->|TEXT| SM
  PARSE -->|CSV| CSVS
  PARSE -->|HTML/PDF| SIDECLI
  SIDECLI -->|HTTP| PY
  SIDECLI -.->|fallback| SM
  PARSE --> GCSABS
  GCSABS --> GCS
  ING --> H2
  CFG --> H2
  SPL -->|search metadata| H2
  SPL -->|download via gcsPath| GCSABS
```

### Component responsibilities

| Layer | Responsibility |
|-------|----------------|
| **Navigator UI** | Onboard, upload, search processed files (**shows Format**), download |
| **Spring + Loom** | Virtual threads for blocking ingest / sidecar / GCS I/O |
| **Python sidecar** | HTML/PDF → text lines (optional; Java fallback if down) |
| **H2** | Configs, jobs, **split file metadata** (`sourceFormat`, `gcsPath`, firm fields…) |
| **GCS** | Binary/text split objects addressed by `gs://bucket/object` |

Search returns **DB metadata only**. Download loads metadata, reads `gcsPath`, then streams the object from storage.

---

## Sequence diagrams

### 1. Onboard a report configuration

Each config is uniquely keyed by **`(reportId, format)`**.  
Example: `POS591` + `TEXT` is separate from `POS591` + `PDF`.

```mermaid
sequenceDiagram
  actor User
  participant UI as Navigator UI
  participant API as ReportConfigController
  participant Svc as ReportConfigService
  participant DB as H2

  User->>UI: Paste / upload JSON config<br/>(reportId + format + patterns)
  UI->>API: POST /api/configs
  API->>Svc: upsert(request)
  Svc->>Svc: Validate regexes + single format
  Svc->>DB: save ReportConfigEntity<br/>PK = (reportId, format)
  DB-->>Svc: saved
  Svc-->>API: ReportConfigResponse
  API-->>UI: 200 JSON
  UI-->>User: Show in Onboarded reports table
```

### 2. Upload, detect format, split by firm

```mermaid
sequenceDiagram
  actor User
  participant UI as Navigator UI
  participant API as ReportIngestController
  participant Ingest as ReportIngestService
  participant Side as Python sidecar
  participant DB as H2 metadata
  participant GCS as ObjectStorage

  User->>UI: Select reportId + format + file
  UI->>API: POST /api/ingest
  API->>Ingest: ingest(...)
  Ingest->>Ingest: Detect format, must match config
  alt HTML/PDF with sidecar enabled
    Ingest->>Side: POST /extract
    Side-->>Ingest: text lines
  else TEXT/CSV or sidecar off
    Ingest->>Ingest: Java line extract or CSV split
  end
  Ingest->>Ingest: State machine or CSV firm split
  loop each firm split
    Ingest->>GCS: upload object to gs://
    Ingest->>DB: save SplitFileEntity
  end
  Ingest-->>UI: job + split metadata
```

### 3. Search and download processed files

```mermaid
sequenceDiagram
  actor User
  participant UI as Navigator UI
  participant API as SplitFileController
  participant Svc as SplitFileService
  participant DB as H2
  participant GCS as ObjectStorage

  User->>UI: Filter by report / format / firm / date
  UI->>API: GET /api/splits?format=HTML&...
  API->>Svc: search(...)
  Svc->>DB: query split_files metadata
  DB-->>UI: rows including sourceFormat + gcsPath

  User->>UI: Click Download
  UI->>API: GET /api/splits/{id}/download
  API->>Svc: loadContent(id)
  Svc->>DB: load metadata → gcsPath
  Svc->>GCS: open(gcsPath)
  GCS-->>UI: file stream + X-GCS-URI header
```

### 4. Streaming state machine (TEXT / HTML / PDF)

After format extraction, lines feed this machine:

```mermaid
stateDiagram-v2
  [*] --> HEADER_SEARCH
  HEADER_SEARCH --> METADATA_EXTRACTION: POS591 + BUSINESS DATE
  METADATA_EXTRACTION --> RECORD_BUFFERING: Firm metadata line
  RECORD_BUFFERING --> RECORD_BUFFERING: Same firm / page header held
  RECORD_BUFFERING --> FLUSH: New Firm id
  FLUSH --> METADATA_EXTRACTION: Start next firm
  RECORD_BUFFERING --> [*]: EOF → flush last firm
```

---

## Report onboarding model

Configs are keyed by `(reportId, format)`. Fields depend on format.

### TEXT / HTML / PDF

Prefer a `triggers` object so each report defines its own split patterns and capture-group mappings (field order is **not** hardcoded).

| Field | Required | Notes |
|-------|----------|-------|
| `reportId` | yes | Logical report type, e.g. `POS591`, `FCM001` |
| `format` | yes | `TEXT`, `HTML`, or `PDF` |
| `name` | no | Display name |
| `triggers` | preferred | Dynamic patterns (see below). When set, flat `*Pattern` fields are derived from it. |
| `headerPattern` | legacy | Header marker regex (required if `triggers` absent) |
| `businessDatePattern` | legacy | Capture group for date (required if `triggers` absent) |
| `pagePattern` | legacy | Capture group for page (required if `triggers` absent) |
| `firmMetadataPattern` | legacy | Firm line regex (required if `triggers` absent). Legacy default groups: exchange, firmId, firmName, profile |
| `dateFormat` | no | Default `MM/dd/yyyy` (overridable per `triggers.businessDate.dateFormat`) |
| `inputFilenamePattern` | no | Landing filename pattern |
| `enabled` | no | Default `true` |

#### `triggers` shape

```json
"triggers": {
  "header": { "pattern": "FCM001" },
  "businessDate": {
    "pattern": "AS OF:\\s*(\\d{2}/\\d{2}/\\d{4})",
    "group": 1,
    "dateFormat": "MM/dd/yyyy"
  },
  "page": { "pattern": "SHEET:\\s*(\\d+)", "group": 1 },
  "firm": {
    "pattern": "MEMBER FIRM\\s+(?<firmId>\\d+)\\s+(?<firmName>.+?)\\s+EXCHANGE\\s+(?<exchange>\\S+)\\s+ACCOUNT TYPE\\s+(?<profile>\\S+)",
    "fields": {
      "firmId": "firmId",
      "firmName": "firmName",
      "exchange": "exchange",
      "profile": "profile"
    },
    "pdfRegion": { "x": 30, "y": 730, "width": 550, "height": 40 }
  },
  "splitOn": "firmId",
  "dataRow": { "pattern": "^\\s*\\d{2}/\\d{2}/\\d{4}\\s+" },
  "pdfRegions": {
    "firmHeader": { "x": 30, "y": 730, "width": 550, "height": 40 }
  }
}
```

- `firm.fields` maps logical names to a capture-group **index** (number) or **named group** (string).
- `splitOn` chooses which firm field keys a new split (default `firmId`).
- `dataRow` replaces the built-in “looks like a data row” heuristic when set.
- `firm.pdfRegion` / `pdfRegions.firmHeader` (PDF points, origin bottom-left) optionally extract firm-header text from a bbox before full-page text.

Sample: `samples/fcm001_config_pdf.json` + `samples/fcm001_multi_firm.txt`. Landing name for the attached report: rename `FCM001.CME.20260810.pdf` → `FCM001.CME.20260810.ready.pdf`.

### CSV

CSV does **not** use line-oriented regex patterns. A CSV config only needs:

| Field | Required | Notes |
|-------|----------|-------|
| `reportId` | yes | Logical report type |
| `format` | yes | Must be `CSV` |
| `name` | no | Display name |
| `splitColumnName` | yes | Column whose distinct values drive the split (`split_column_name` alias accepted) |
| `inputFilenamePattern` | no | Landing filename pattern. Default `{reportId}.{exchange}.{yyyyMMdd}.{status}`. Use `{reportId}.{exchange}.{yyyyMMdd}.{status}.csv` when inputs end with `.csv`. |
| `outputSplitFilenamePattern` | no | **Filename only** (no directories), e.g. `{reportId}.[firm_id].yyyyMMdd`. Storage path is derived from the date in the report filename. |
| `enabled` | no | Default `true` |

Default leaf filename:

```text
{reportId}.[firm_id].yyyyMMdd
```

Stored as:

```text
gs://{bucket}/{reportId}/{yyyy}/{MM}/{dd}/split/{reportId}.{firmId}.{yyyyMMdd}
```

(directory from report date; leaf from `outputSplitFilenamePattern`)

Placeholders in the leaf pattern:
- `[firm_id]` (or `[{splitColumnName}]`) — split column value
- `yyyyMMdd` — compact date
- `{reportId}` — report id, lowercased

Example config:

```json
{
  "reportId": "NITE001",
  "format": "CSV",
  "name": "NITE001 — CSV",
  "splitColumnName": "firm_id",
  "inputFilenamePattern": "{reportId}.{exchange}.{yyyyMMdd}.{status}.csv",
  "outputSplitFilenamePattern": "{reportId}.[firm_id].yyyyMMdd",
  "enabled": true
}
```

**Rule:** one config cannot cover multiple formats. Unique key = `(reportId, format)`.

Sample configs:

- [`samples/pos591_config_text.json`](samples/pos591_config_text.json)
- [`samples/pos591_config_html.json`](samples/pos591_config_html.json)
- [`samples/pos591_config_pdf.json`](samples/pos591_config_pdf.json)
- [`samples/pos591_config_csv.json`](samples/pos591_config_csv.json)
- [`samples/nite001_config_csv.json`](samples/nite001_config_csv.json)

---

## Parser pipeline by format

| Format | Processing |
|--------|------------|
| **TEXT** | Java line stream → state machine |
| **HTML** | Python sidecar (BeautifulSoup) preferred → state machine; Java Jsoup fallback |
| **PDF** | Python sidecar (pypdf) preferred → state machine; Java PDFBox fallback |
| **CSV** | Apache Commons CSV split by `splitColumnName` using `outputSplitFilenamePattern` |

Object key pattern for line-oriented formats (includes format so TEXT/HTML/PDF rows do not collide):

```text
gs://{bucket}/{reportId}/{format}/{yyyy}/{mm}/{dd}/firm_{firmId}/{subId}.txt
```

CSV split leaf names come from `outputSplitFilenamePattern` (default `{reportId}.[firm_id].yyyyMMdd`).
The directory is always `{reportId}/{yyyy}/{MM}/{dd}/split/` from the date in the report filename.

### Landing files (preferred)

`inputFilenamePattern` on the config defines the landing name. Default:

```text
{reportId}.{exchange}.{yyyyMMdd}.{status}
→ gs://{bucket}/{reportIdLower}/{yyyy}/{MM}/{dd}/{leaf}
```

NITE001 demo uses a trailing `.csv`:

```text
{reportId}.{exchange}.{yyyyMMdd}.{status}.csv
NITE001.test.20260809.ready.csv
```

Claim rebuilds the leaf from the same pattern: `ready` → `processing` → `done` / `failed`.
Matching is by `inputFilenamePattern` + captured `reportId`; format comes from that config.
See [`docs/GCS_LAYOUT.md`](docs/GCS_LAYOUT.md).

External download without search: `POST /api/gcs/resolve` / `POST /api/gcs/download` with
`{ reportId, businessDate, filename }`.

---

## Prerequisites

| Tool | Version |
|------|---------|
| JDK | **21+** (Project Loom / virtual threads) |
| Maven | **3.8+** |
| Python | **3.11+** (optional, for HTML/PDF sidecar) |
| Browser | Modern Chromium / Firefox / Safari |

```bash
java -version
mvn -v
python3 --version   # optional
```

---

## Build

```bash
cd cmod-replacement/app
mvn clean package
```

---

## Start the application

### 1) Spring Boot (required)

```bash
cd cmod-replacement/app
mvn spring-boot:run
```

### 2) Python sidecar (optional, for HTML/PDF)

```bash
cd cmod-replacement/sidecar
python3 -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt
uvicorn app.main:app --host 0.0.0.0 --port 8091
```

Enable in Spring (`application.yml`):

```yaml
cmod:
  sidecar:
    enabled: true
    base-url: http://localhost:8091
```

### URLs

| Surface | URL |
|---------|-----|
| **Navigator UI** | http://localhost:8080/ |
| **API** | http://localhost:8080/api/configs |
| **H2 console** | http://localhost:8080/h2-console |
| **Sidecar health** | http://localhost:8091/health |

H2: JDBC `jdbc:h2:mem:cmod`, user `sa`, blank password.

GCS demo objects land under `app/data/gcs/cmod-demo-bucket/...` while metadata stores `gs://cmod-demo-bucket/...`.

---

## Verify with the UI

1. Open http://localhost:8080/
2. **Onboard** — seeded `POS591` × TEXT/HTML/PDF/CSV
3. **Upload** — e.g. `POS591 · TEXT` + `samples/pos591_multi_firm.txt`
4. **Processed files** — table shows **Format** (TEXT/HTML/PDF/CSV), **GCS URI**, filters by format; Download streams via stored `gs://` path

---

## API reference

| Method | Path | Purpose |
|--------|------|---------|
| `GET` | `/api/configs` | List onboarded configs |
| `POST` | `/api/configs` | Upsert JSON config (`format` required) |
| `POST` | `/api/configs/upload` | Upsert from multipart JSON file |
| `DELETE` | `/api/configs/{reportId}/{format}` | Delete one config |
| `POST` | `/api/ingest?reportId=&format=` | Upload + split (format must match file) |
| `GET` | `/api/ingest/{jobId}` | Ingest job status |
| `GET` | `/api/splits` | Search metadata (`reportId`, `format`/`sourceFormat`, `firmId`, `exchange`, `businessDate`) |
| `GET` | `/api/splits/{id}` | Split metadata |
| `GET` | `/api/splits/{id}/gcs-uri` | Return stored `gs://` URI |
| `GET` | `/api/splits/{id}/download` | Resolve `gcsPath` → stream object |

Example ingest (TEXT):

```bash
curl -X POST "http://localhost:8080/api/ingest?reportId=POS591&format=TEXT" \
  -F "file=@samples/pos591_multi_firm.txt"
```

Format mismatch example (rejected):

```bash
curl -X POST "http://localhost:8080/api/ingest?reportId=POS591&format=PDF" \
  -F "file=@samples/pos591_multi_firm.txt;type=text/plain"
# → 400 file format TEXT does not match config format PDF
```

---

## Project layout

```text
cmod-replacement/
├── README.md
├── app/                      ← Spring Boot Java 21 + Loom
├── sidecar/                  ← Python FastAPI HTML/PDF extractor
├── samples/
└── docs/
```

---

## Tests

```bash
cd cmod-replacement/app
mvn test
```

Coverage includes multi-firm TEXT splits, HTML/PDF/CSV paths, and format-mismatch rejection.

---

## Further docs

| Doc | Content |
|-----|---------|
| [`docs/PLAN.md`](docs/PLAN.md) | Product plan / GCP roadmap |
| [`docs/STATE_MACHINE.md`](docs/STATE_MACHINE.md) | Parser states & regexes |
| [`docs/API_CONTRACT.md`](docs/API_CONTRACT.md) | Metadata contract draft |
| [`docs/GCS_LAYOUT.md`](docs/GCS_LAYOUT.md) | Future GCS path conventions |
| [`app/README.md`](app/README.md) | App-focused quick reference |
