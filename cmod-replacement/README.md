# CMOD Replacement

Custom streaming replacement for IBM CMOD on a local Spring Boot demo.

Onboard report definitions as JSON (**one format per config**), upload clearing reports (**TEXT / HTML / PDF / CSV**), stream-split by firm, index metadata in **H2 (in-memory)**, and browse/download splits in the Navigator UI.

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
    UI["Static UI<br/>Onboard · Upload · Processed files<br/>Light / Dark theme"]
  end

  subgraph SpringBoot["Spring Boot app — :8080"]
    API["REST Controllers<br/>/api/configs · /api/ingest · /api/splits"]
    CFG["ReportConfigService"]
    ING["ReportIngestService"]
    SPL["SplitFileService"]
    PARSE["ReportSplitRunner"]
    FMT["Format layer<br/>TEXT · HTML · PDF · CSV"]
    SM["StreamingReportSplitter<br/>state machine"]
    CSVS["CsvFirmSplitter"]
  end

  subgraph Storage["Local storage"]
    H2[("H2 in-memory<br/>report_configs<br/>ingest_jobs<br/>split_files")]
    UP["data/uploads/"]
    OUT["data/splits/<br/>{reportId}/{yyyy}/{mm}/{dd}/firm_{id}/"]
  end

  UI -->|HTTP| API
  API --> CFG
  API --> ING
  API --> SPL
  CFG --> H2
  ING --> H2
  ING --> UP
  ING --> PARSE
  PARSE --> FMT
  FMT -->|TEXT / HTML / PDF lines| SM
  FMT -->|CSV rows| CSVS
  SM --> OUT
  CSVS --> OUT
  SPL --> H2
  SPL --> OUT
```

### Component responsibilities

| Layer | Responsibility |
|-------|----------------|
| **Navigator UI** | Onboard JSON configs, upload reports, filter/download splits |
| **Config API** | Persist `(reportId, format)` definitions + regex / CSV mappings |
| **Ingest API** | Accept upload, validate format match, run splitter, index metadata |
| **Splits API** | Search metadata; stream file download/preview |
| **Format layer** | Detect extension/content-type; extract lines (Jsoup / PDFBox) or CSV rows |
| **State machine** | Firm-boundary streaming split for TEXT/HTML/PDF |
| **H2** | In-memory metadata repository (lost on restart) |
| **Filesystem** | Uploaded originals + firm-scoped split outputs |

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
  participant DB as H2
  participant FS as Local disk
  participant Runner as ReportSplitRunner
  participant Parser as Splitter<br/>(state machine or CSV)

  User->>UI: Select reportId + format<br/>Choose file (.txt/.html/.pdf/.csv)
  UI->>API: POST /api/ingest?reportId=&format=<br/>multipart file
  API->>Ingest: ingest(reportId, format, file)
  Ingest->>DB: load config (reportId, format)
  Ingest->>Ingest: Detect file format<br/>reject if ≠ config.format
  Ingest->>FS: write data/uploads/...
  Ingest->>DB: create IngestJob RUNNING
  Ingest->>Runner: splitToDirectory(config, file)
  alt TEXT / HTML / PDF
    Runner->>Parser: extract lines → StreamingReportSplitter
  else CSV
    Runner->>Parser: CsvFirmSplitter by firm columns
  end
  Parser->>FS: write firm splits under data/splits/...
  Parser-->>Runner: List of SplitResult
  Runner-->>Ingest: splits
  Ingest->>DB: save SplitFileEntity rows + job COMPLETED
  Ingest-->>API: IngestJobResponse
  API-->>UI: job + split metadata
  UI-->>User: Links to download each firm split
```

### 3. Search and download processed files

```mermaid
sequenceDiagram
  actor User
  participant UI as Navigator UI
  participant API as SplitFileController
  participant Svc as SplitFileService
  participant DB as H2
  participant FS as data/splits

  User->>UI: Apply filters<br/>(reportId, firmId, exchange, date)
  UI->>API: GET /api/splits?...
  API->>Svc: search(...)
  Svc->>DB: query split_files
  DB-->>Svc: rows
  Svc-->>UI: SplitFileResponse[]
  UI-->>User: Results table

  User->>UI: Click Download
  UI->>API: GET /api/splits/{id}/download
  API->>Svc: loadContent(id)
  Svc->>DB: resolve storagePath
  Svc->>FS: read file
  FS-->>UI: file stream (attachment)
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

| Field | Required | Notes |
|-------|----------|-------|
| `reportId` | yes | Logical report type, e.g. `POS591` |
| `format` | yes | Exactly one of `TEXT`, `HTML`, `PDF`, `CSV` |
| `headerPattern` | yes | Header marker regex (line-oriented formats) |
| `businessDatePattern` | yes | Capture group 1 = date |
| `pagePattern` | yes | Capture group 1 = page |
| `firmMetadataPattern` | yes | Groups: exchange, firmId, firmName, profile |
| `dateFormat` | no | Default `MM/dd/yyyy` |
| `csv` | for CSV | Column mapping (`firm_id`, etc.) |
| `enabled` | no | Default `true` |

**Rule:** one config cannot cover multiple formats. Unique key = `(reportId, format)`.

Sample configs:

- [`samples/pos591_config_text.json`](samples/pos591_config_text.json)
- [`samples/pos591_config_html.json`](samples/pos591_config_html.json)
- [`samples/pos591_config_pdf.json`](samples/pos591_config_pdf.json)
- [`samples/pos591_config_csv.json`](samples/pos591_config_csv.json)

---

## Parser pipeline by format

| Format | Detection | Processing |
|--------|-----------|------------|
| **TEXT** (`.txt`) | Extension / `text/plain` | Line stream → state machine |
| **HTML** (`.html`) | Extension / `text/html` | Jsoup extract → state machine |
| **PDF** (`.pdf`) | Extension / `application/pdf` | PDFBox text extract → state machine |
| **CSV** (`.csv`) | Extension / `text/csv` | Column-based firm split |

Split output path pattern:

```text
data/splits/{reportId}/{yyyy}/{mm}/{dd}/firm_{firmId}/{subId}.{txt|csv}
```

---

## Prerequisites

| Tool | Version |
|------|---------|
| JDK | **21+** |
| Maven | **3.8+** (or use a local `mvn`) |
| Browser | Modern Chromium / Firefox / Safari |

Optional: Git, to clone this repo.

Check:

```bash
java -version
mvn -v
```

---

## Build

From the module root:

```bash
cd cmod-replacement/app
mvn clean package
```

This compiles sources, runs unit tests, and produces:

```text
app/target/cmod-replacement-0.1.0-SNAPSHOT.jar
```

Skip tests (not recommended):

```bash
mvn clean package -DskipTests
```

---

## Start the application

### Option A — Maven (recommended for demo)

```bash
cd cmod-replacement/app
mvn spring-boot:run
```

### Option B — runnable JAR

```bash
cd cmod-replacement/app
mvn clean package
java -jar target/cmod-replacement-0.1.0-SNAPSHOT.jar
```

### URLs

| Surface | URL |
|---------|-----|
| **Navigator UI** | http://localhost:8080/ |
| **API example** | http://localhost:8080/api/configs |
| **H2 console** | http://localhost:8080/h2-console |

H2 login:

| Field | Value |
|-------|--------|
| JDBC URL | `jdbc:h2:mem:cmod` |
| User | `sa` |
| Password | *(blank)* |

On startup the app seeds four demo configs: `POS591/TEXT`, `POS591/HTML`, `POS591/PDF`, `POS591/CSV`.

Stop with `Ctrl+C`. H2 data is **in-memory** and cleared on restart; files under `app/data/` remain on disk.

---

## Verify with the UI

1. Open http://localhost:8080/
2. **Onboard** — confirm seeded configs, or load a sample JSON and **Save configuration**
3. **Upload** — select e.g. `POS591 · TEXT`, upload [`samples/pos591_multi_firm.txt`](samples/pos591_multi_firm.txt)
4. Expect firms **445** and **912**
5. **Processed files** — filter by Firm ID `445` and **Download**

Other samples: `pos591_multi_firm.html`, `pos591_multi_firm.csv` (use matching format in the dropdown).

Theme toggle (light/dark) is in the header; preference is stored in `localStorage`.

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
| `GET` | `/api/splits` | Search splits (`reportId`, `firmId`, `exchange`, `businessDate`) |
| `GET` | `/api/splits/{id}` | Split metadata |
| `GET` | `/api/splits/{id}/download` | Download split file |
| `GET` | `/api/splits/{id}/preview` | Inline preview |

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
├── README.md                 ← this file
├── app/                      ← runnable Spring Boot module
│   ├── pom.xml
│   ├── README.md
│   ├── data/                 ← runtime uploads + splits (gitignored)
│   └── src/main/
│       ├── java/com/nitesh/cmod/
│       │   ├── api/          ← REST controllers
│       │   ├── config/       ← storage, seeder, web
│       │   ├── domain/       ← JPA entities
│       │   ├── dto/
│       │   ├── parser/       ← state machine, CSV splitter, formats
│       │   ├── repository/
│       │   └── service/
│       └── resources/
│           ├── application.yml
│           └── static/       ← Navigator UI
├── samples/                  ← configs + multi-firm fixtures
└── docs/                     ← long-form plan / contracts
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
