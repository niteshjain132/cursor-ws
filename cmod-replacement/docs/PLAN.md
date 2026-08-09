# CMOD Replacement — Implementation Plan

## Status

**Runnable demo** in [`app/`](../app/) — H2 in-memory metadata, JSON report onboarding UI, upload/split, processed-files browser.

Longer-term GCP/GCS items remain below for production hardening.

---

## Demo stack (implemented)

| Concern | Choice |
|---------|--------|
| Metadata DB | **H2 in-memory** (`jdbc:h2:mem:cmod`) |
| Split storage | Local `data/splits/...` (GCS-style path recorded in metadata) |
| UI | Static Navigator at `/` — tabs: Onboard config · Upload report · Processed files |
| Parser | Config-driven streaming state machine (Java) |

---

## 1. Problem statement

IBM CMOD archives and serves exchange clearing reports. We replace that path with a **custom streaming splitter on GCP** that:

1. Ingests multi-gigabyte fixed-width reports (`TXT` first; `PDF`/`HTML` later).
2. Splits by **Firm** without loading the full file into RAM.
3. Writes firm-scoped sub-reports to GCS.
4. Indexes searchable metadata.
5. Exposes a Search API + Navigator UI for preview/download via signed URLs.

Primary report format: **CME POS591 — Daily Trade and Position Register**.

---

## 2. Goals & non-goals

### Goals

- Line-by-line streaming; peak memory bounded to a small buffer (target **&lt; 32 MB** working set for text path, excluding GCS client buffers).
- Correct firm boundaries using header/`Firm:` transitions.
- Metadata searchable by `reportId`, `firmId`, `exchange`, `businessDate`.
- Signed GCS URLs for Navigator download/preview.
- Deterministic GCS object layout: `gs://<bucket>/POS591/YYYY/MM/DD/firm_<id>/<sub_id>.txt`.

### Non-goals (phase 1)

- Full CMOD feature parity (retention policies, folder ACLs, print streams).
- OCR / binary PDF glyph extraction (phase 2: extract text layer or convert upstream).
- Real-time websocket push of parse progress (batch job status API is enough).
- Cross-report analytics / aggregation.

---

## 3. Report structure (POS591)

Observed markers in fixed-width clearing text:

| Marker | Example | Use |
|--------|---------|-----|
| Report id + date + page | `POS591` … `BUSINESS DATE: 06/05/2026` … `PAGE: 1` | Header state; page counting |
| Firm metadata | `Exch: CME  Firm: 445 CANTOR FITZGERALD  Origin: CUST  Position ACC: 445 CANTOR FITZGERALD  Profile: ZPLUS` | Firm split key + index fields |
| Dashed separators | `-------` | Section noise; keep in buffer as-is |
| Totals | `*** CONTRACT TOTALS ***`, `*** PRODUCT TOTALS ***` | Stay inside current firm buffer |

**Split rule:** when a new `Firm:` value appears (or EOF), flush the previous firm’s buffered stream to GCS and start a new sub-report.

---

## 4. Architecture

```text
┌─────────────┐   object notify / job    ┌──────────────────────┐
│ GCS landing │ ───────────────────────► │ Parser job (Cloud    │
│ (raw/)      │                          │ Run / GKE / worker)  │
└─────────────┘                          │  StateMachineParser  │
                                         └──────────┬───────────┘
                                                    │ write objects
                                                    │ upsert metadata
                         ┌──────────────────────────┼──────────────────────────┐
                         ▼                          ▼                          ▼
                  ┌─────────────┐          ┌─────────────────┐         ┌────────────┐
                  │ GCS splits/ │          │ MetadataRepository│         │ Job metrics│
                  │ POS591/...  │          │ (SQL / Firestore) │         │ (optional) │
                  └──────┬──────┘          └────────┬────────┘         └────────────┘
                         │                          │
                         │                   Spring Boot API
                         │                   /api/reports/search
                         │                   /api/reports/{id}/download-url
                         │                          │
                         └──────── signed URL ──────┤
                                                    ▼
                                            Navigator Search UI
```

### Components

1. **Parser (`parser/`)** — streaming state machine; GCS read/write; emits `ReportMetadata` records.
2. **API (`api/`)** — Spring Boot; repository abstraction; signed URL controller.
3. **Navigator UI (`navigator-ui/`)** — search filters + results table + download action.
4. **Samples (`samples/`)** — synthetic multi-firm POS591 text for unit/integration tests.

---

## 5. Parser design (streaming state machine)

States:

| State | Entry | Actions | Exit |
|-------|-------|---------|------|
| `HEADER_SEARCH` | Start / after flush | Scan for `POS591` + `BUSINESS DATE` | → `METADATA_EXTRACTION` on header match |
| `METADATA_EXTRACTION` | Header found | Capture `exch`, `firmId`, `firmName`, `profile`, `businessDate` | → `RECORD_BUFFERING` when firm known |
| `RECORD_BUFFERING` | Firm active | Append lines to rolling write buffer; count pages/records | → `FLUSH_AND_SPLIT` on new Firm or EOF |
| `FLUSH_AND_SPLIT` | Firm change / EOF | Stream buffer to GCS path; persist metadata; reset buffer | → `METADATA_EXTRACTION` or done |

Memory strategy:

- Do **not** accumulate the whole firm in a `StringBuilder` if a single firm can be multi-GB.
- Prefer **open GCS write channel early** once firm metadata is known, and flush lines in chunks (e.g. 256 KB–1 MB).
- Keep only: current state, current metadata, counters, and the active write stream.

Regex patterns (see [`STATE_MACHINE.md`](STATE_MACHINE.md)):

- Header: `POS591`, `BUSINESS DATE:\s*(\d{2}/\d{2}/\d{4})`, `PAGE:\s*(\d+)`
- Metadata: `Exch:\s*(\S+).*?Firm:\s*(\d+)\s+(.+?)\s+Origin:.*?Profile:\s*(\S+)`

Language plan:

- **Java** implementation under `parser/` (production path; same JVM family as Spring Boot).
- **Python** reference under `parser/python/` for Cloud Functions / ad-hoc ops (optional, same state machine).

---

## 6. Metadata model

Stored per split payload:

| Field | Type | Example |
|-------|------|---------|
| `id` | UUID / string | generated |
| `reportId` | string | `POS591` |
| `businessDate` | date (`YYYY-MM-DD`) | `2026-06-05` |
| `exchange` | string | `CME` |
| `firmId` | string | `445` |
| `firmName` | string | `CANTOR FITZGERALD` |
| `profile` | string | `ZPLUS` |
| `gcsPath` | string URI | `gs://bucket/POS591/2026/06/05/firm_445/0001.txt` |
| `pageCount` | int | `12` |
| `recordCount` | int | `1840` |
| `sourceObject` | string URI | landing object |
| `createdAt` | timestamp | ingest time |

`MetadataRepository` methods (abstraction):

- `save(ReportMetadata)`
- `search(ReportSearchCriteria)` — dynamic filters on `reportId`, `firmId`, `exchange`, `businessDate` (range optional)
- `findById(id)`

Backends (swap via Spring profile):

- Phase 1: **Postgres** (`JdbcMetadataRepository`) — strong query/filter support.
- Alt: **Firestore** for serverless ops.

---

## 7. Spring Boot Search API

Endpoints (draft — full contract in [`API_CONTRACT.md`](API_CONTRACT.md)):

| Method | Path | Purpose |
|--------|------|---------|
| `GET` | `/api/reports/search` | Filter by reportId, firmId, exchange, businessDate; paginated |
| `GET` | `/api/reports/{id}` | Metadata detail |
| `GET` | `/api/reports/{id}/download-url` | V4 signed URL (GET, short TTL) for Navigator |
| `GET` | `/api/reports/{id}/preview-url` | Same, optional inline disposition |

Auth: service account / IAP / OIDC (align with existing Navigator). Parser job SA: write GCS + write metadata. API SA: read GCS (sign) + read metadata.

---

## 8. Navigator Search UI

Single-purpose search section (no card clutter):

**Filters:** Report ID, Firm ID, Exchange, Business Date (from/to).

**Results table columns:**

| Report ID | Firm ID | Firm Name | Exchange | Business Date | Download |
|-----------|---------|-----------|----------|---------------|----------|

Download button calls `/download-url` then navigates to the signed GCS URL.

---

## 9. GCS layout

```text
gs://<bucket>/
  landing/raw/{yyyy}/{mm}/{dd}/{filename}          # optional ingest drop
  POS591/{yyyy}/{mm}/{dd}/firm_{firmId}/{subId}.txt
```

Example:

`gs://clearing-reports/POS591/2026/06/05/firm_445/0001.txt`

Details: [`GCS_LAYOUT.md`](GCS_LAYOUT.md).

---

## 10. Implementation phases

### Phase 0 — Scaffold (this PR)

- Create `cmod-replacement/` module + docs + sample fixture.
- Agree on state machine, metadata schema, API shapes.

### Phase 1 — Parser MVP (TXT only)

- Java streaming reader + state machine.
- Local filesystem writer (dev) + GCS writer (prod).
- Unit tests against `samples/pos591_multi_firm.txt`.
- Emit metadata JSON lines / DB upserts.

### Phase 2 — Metadata API

- Spring Boot module with `MetadataRepository`.
- Search + signed URL endpoints.
- Integration tests with Testcontainers (Postgres) + fake GCS or emulator.

### Phase 3 — Navigator UI

- Search form + results table wired to API.
- Download via signed URL.

### Phase 4 — Hardening

- HTML path (strip tags → same line parser).
- PDF text-layer extraction pipeline (upstream convert preferred).
- Observability: parse throughput lines/sec, firm split count, failures.
- Backpressure / resume (checkpoint last byte offset) for 10 GB restarts.

---

## 11. Risks & mitigations

| Risk | Mitigation |
|------|------------|
| Firm section larger than RAM | Stream-to-GCS as soon as firm is known; no full in-memory firm buffer |
| Ambiguous / missing Firm lines | Stay in `HEADER_SEARCH`; emit dead-letter object + alert |
| Date formats vary | Normalize to ISO `YYYY-MM-DD` at extract time; keep raw string in debug log |
| Duplicate firm blocks same day | Increment `subId` (`0001`, `0002`, …) per firm per business date |
| Signed URL leakage | Short TTL (e.g. 5–15 min); auth on API; no public buckets |
| PDF binary input | Phase 1 rejects non-text; phase 4 converts with dedicated job |

---

## 12. Acceptance criteria (MVP)

- [ ] 100 MB+ synthetic multi-firm TXT splits correctly by `firmId` without OOM.
- [ ] Peak parser heap stays within configured limit under load test.
- [ ] Metadata rows match split GCS objects 1:1.
- [ ] Search API returns filtered rows for `firmId=445` + `businessDate=2026-06-05`.
- [ ] Navigator table shows columns above and Download opens a valid signed URL.
- [ ] Sample fixture tests green in CI.

---

## 13. Suggested package map (when coding starts)

```text
cmod-replacement/
  parser/
    java/  com.nitesh.cmod.parser.{state,extract,gcs,job}
  api/
    src/main/java/com/nitesh/cmod/{api,domain,repository,gcs}
  navigator-ui/
    src/  (SearchPage, ResultsTable, api client)
  samples/
    pos591_multi_firm.txt
  docs/
    PLAN.md (this file)
```

---

## 14. Open decisions (defaults chosen for planning)

| Decision | Default | Notes |
|----------|---------|-------|
| Primary language for parser | **Java 17** | Align with Spring Boot API |
| Metadata store | **H2 in-memory (demo)** / Postgres later | Demo uses H2; production can swap JDBC URL |
| Job runner | **Cloud Run Jobs** | Simple long-running stream; Dataflow if fan-out needed later |
| UI stack | **Vite + React** | Standalone until Navigator shell integration |
| Text encoding | **UTF-8 / CP037 detect later** | Start with UTF-8; add EBCDIC if mainframe dump requires it |
