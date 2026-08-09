# CMOD Replacement App

Runnable Spring Boot demo: JSON report onboarding, streaming firm split, H2 metadata, Navigator UI.

## Run

```bash
cd app
mvn spring-boot:run
```

Open http://localhost:8080

H2 console: http://localhost:8080/h2-console  
(JDBC URL `jdbc:h2:mem:cmod`, user `sa`, blank password)

## UI tabs

1. **Onboard config** — paste/upload JSON report definition (patterns + `supportedFormats` + optional `csv` mapping).
2. **Upload report** — pick onboarded `reportId`, upload `.txt` / `.html` / `.pdf` / `.csv`.
3. **Processed files** — filter splits by report / firm / exchange / business date; download.

## API

| Method | Path | Purpose |
|--------|------|---------|
| GET/POST | `/api/configs` | List / upsert JSON config |
| POST | `/api/configs/upload` | Multipart JSON file onboard |
| POST | `/api/ingest?reportId=` | Upload report + split |
| GET | `/api/splits` | Filter processed files |
| GET | `/api/splits/{id}/download` | Download split |

## Formats

| Format | Handling |
|--------|----------|
| TEXT (`.txt`) | Line-by-line state machine |
| HTML (`.html`) | Jsoup text extract → state machine |
| PDF (`.pdf`) | PDFBox text extract → state machine |
| CSV (`.csv`) | Column-based firm split (`csv` mapping in config) |

## Storage

- Metadata: **H2 in-memory**
- Split files: `data/splits/{reportId}/{yyyy}/{mm}/{dd}/firm_{id}/{subId}.{txt|csv}`
- Uploads: `data/uploads/`

## Tests

```bash
cd app && mvn test
```
