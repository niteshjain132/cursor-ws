# CMOD Replacement App

Runnable Spring Boot module. For full architecture, sequence diagrams, and build/start guide see the parent [`../README.md`](../README.md).

## Quick start

```bash
cd app
mvn spring-boot:run
```

Open http://localhost:8080

H2 console: http://localhost:8080/h2-console  
(JDBC URL `jdbc:h2:mem:cmod`, user `sa`, blank password)


## UI tabs

1. **Onboard config** — paste/upload JSON with a single `format` (`TEXT` \| `HTML` \| `PDF` \| `CSV`). Same `reportId` may exist once per format.
2. **Upload report** — pick onboarded `reportId + format`, upload a matching file.
3. **Processed files** — filter splits by report / firm / exchange / business date; download.

## API

| Method | Path | Purpose |
|--------|------|---------|
| GET/POST | `/api/configs` | List / upsert JSON config (`format` required) |
| POST | `/api/configs/upload` | Multipart JSON file onboard |
| POST | `/api/ingest?reportId=&format=` | Upload report + split (file must match format) |
| GET | `/api/splits` | Filter processed files |
| GET | `/api/splits/{id}/download` | Download split |

## Formats

Each onboarded config binds to **exactly one** format:

| Format | Handling |
|--------|----------|
| TEXT (`.txt`) | Line-by-line state machine |
| HTML (`.html`) | Jsoup text extract → state machine |
| PDF (`.pdf`) | PDFBox text extract → state machine |
| CSV (`.csv`) | Split by `splitColumnName`; keys from `outputSplitFilenamePattern` |

## Storage

- Metadata: **H2 in-memory**
- Split files (TEXT/HTML/PDF): `data/splits/{reportId}/{format}/{yyyy}/{mm}/{dd}/firm_{id}/{subId}.txt`
- Split files (CSV): pattern from `outputSplitFilenamePattern` (default `{reportId}.[firm_id].yyyyMMdd.csv` → e.g. `pos591.445.20260605.csv`)
- Uploads: `data/uploads/`

## Tests

```bash
cd app && mvn test
```
