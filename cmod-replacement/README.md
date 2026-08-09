# CMOD Replacement

Custom GCP replacement for IBM CMOD: stream multi-gigabyte fixed-width exchange clearing reports (e.g. CME **POS591**), split by firm into GCS, index metadata for search, and serve signed download URLs to a Navigator UI.

## Status

**Planning complete** — see [`docs/PLAN.md`](docs/PLAN.md) for the full design. Implementation follows the phased plan below.

## Module layout

| Path | Purpose |
|------|---------|
| [`docs/`](docs/) | Architecture plan, state machine, API contract, GCS layout |
| [`parser/`](parser/) | Streaming state-machine splitter (Java primary; Python reference) |
| [`api/`](api/) | Spring Boot search API + `MetadataRepository` + signed GCS URLs |
| [`navigator-ui/`](navigator-ui/) | Search table UI (Report ID, Firm, Exchange, Date, Download) |
| [`samples/`](samples/) | Synthetic POS591 fixtures for local parser tests |

## High-level flow

```text
Raw report (2–10 GB TXT/PDF/HTML)
        │
        ▼
┌───────────────────────────────┐
│ Streaming state-machine       │  line-by-line; never load full file
│ HEADER → METADATA → BUFFER    │
│ → FLUSH_AND_SPLIT             │
└───────────────┬───────────────┘
                │ write stream + metadata
                ▼
     GCS bucket + Abstract Metadata Repo
                │
                ▼
     Spring Boot Search API → Navigator UI
```

## Quick links

- [Implementation plan](docs/PLAN.md)
- [State machine & regexes](docs/STATE_MACHINE.md)
- [API & metadata contract](docs/API_CONTRACT.md)
- [GCS path conventions](docs/GCS_LAYOUT.md)

## Tech choices (planned)

| Layer | Choice | Rationale |
|-------|--------|-----------|
| Parser | Java 17 + GCS client (primary); Python 3.11 reference | Matches Spring Boot stack; Python for fast prototyping / Cloud Functions |
| Runtime | Cloud Run / GKE job or Dataflow-style batch | Long-running stream over large objects |
| Metadata | Firestore or Cloud SQL (Postgres) behind `MetadataRepository` | Dynamic filters on firm/date/exchange |
| API | Spring Boot 3.x | Signed URL generation + search |
| UI | Vite + React (or existing Navigator shell) | Search table + download CTA |
