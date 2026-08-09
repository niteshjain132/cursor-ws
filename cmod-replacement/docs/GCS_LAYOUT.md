# GCS Layout

Local emulator root: `data/gcs/{bucket}/` (simulates a GCS bucket).

## Landing / source (extensionless)

Filename convention (no `.csv` / `.pdf` / `.html`):

```text
{reportId}.{exchange}.{yyyyMMdd}.ready
NITE001.NASDAQ.20260809.ready
```

Deterministic object key (no recursive search):

```text
{reportIdLower}/{yyyy}/{MM}/{dd}/{leaf}
nite001/2026/08/09/NITE001.NASDAQ.20260809.ready
```

URI:

```text
gs://cmod-demo-bucket/nite001/2026/08/09/NITE001.NASDAQ.20260809.ready
```

### Claim / status suffixes

| Suffix | Meaning |
|--------|---------|
| `.ready` | Landed, waiting to be claimed |
| `.processing` | Claimed — rename before split to avoid double processing |
| `.done` | Successfully processed |
| `.failed` | Processing failed |

## Split outputs

Directory is always from reportId + date in the report filename (not from
`outputSplitFilenamePattern`):

```text
{reportIdLower}/{yyyy}/{MM}/{dd}/split/{outputFileName}
nite001/2026/08/09/split/nite001.445.20260809
```

`outputSplitFilenamePattern` is the **leaf only**, e.g. `{reportId}.[firm_id].yyyyMMdd`.

## External download (compose URI from body)

`POST /api/gcs/resolve` or `POST /api/gcs/download`:

```json
{
  "reportId": "NITE001",
  "businessDate": "2026-08-09",
  "filename": "NITE001.NASDAQ.20260809.done"
}
```

Builds `gs://{bucket}/nite001/2026/08/09/NITE001.NASDAQ.20260809.done` directly — no listing.

For a firm split, set `"filename": "split/nite001.222.20260809"`.

## Config lookup

reportId is parsed from the landing filename. Exactly **one enabled** config must exist for that
reportId; its `format` (CSV/TEXT/HTML/PDF) drives processing.
