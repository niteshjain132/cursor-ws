# GCS Layout

Local emulator root: `data/gcs/{bucket}/` (simulates a GCS bucket).

## Landing / source

The **input filename pattern is part of the report JSON config**
(`inputFilenamePattern`). Tokens:

| Token | Meaning |
|-------|---------|
| `{reportId}` | Report id (must match the config's `reportId`) |
| `{exchange}` | Exchange / venue token (optional in pattern) |
| `{yyyyMMdd}` | Business date from the filename |
| `{status}` | `ready` \| `processing` \| `done` \| `failed` |

A literal status segment is also accepted and treated as `{status}`:

```text
{reportId}.{exchange}.{yyyyMMdd}.ready
→ same as {reportId}.{exchange}.{yyyyMMdd}.{status}
```

Default pattern:

```text
{reportId}.{exchange}.{yyyyMMdd}.{status}
NITE001.NASDAQ.20260809.ready
```

CSV with a trailing extension (seeded NITE001 demo):

```text
{reportId}.{exchange}.{yyyyMMdd}.{status}.csv
NITE001.test.20260809.ready.csv
```

Status transitions rebuild the leaf from the same pattern (so trailing `.csv` is
preserved):

```text
NITE001.test.20260809.ready.csv
→ NITE001.test.20260809.processing.csv
→ NITE001.test.20260809.done.csv
```

Deterministic object key (no recursive search):

```text
{reportIdLower}/{yyyy}/{MM}/{dd}/{leaf}
nite001/2026/08/09/NITE001.test.20260809.ready.csv
```

URI:

```text
gs://cmod-demo-bucket/nite001/2026/08/09/NITE001.test.20260809.ready.csv
```

### Claim / status suffixes

| Status | Meaning |
|--------|---------|
| `ready` | Landed, waiting to be claimed |
| `processing` | Claimed — rename before split to avoid double processing |
| `done` | Successfully processed |
| `failed` | Processing failed |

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
  "filename": "NITE001.test.20260809.done.csv"
}
```

Builds `gs://{bucket}/nite001/2026/08/09/NITE001.test.20260809.done.csv` directly — no listing.

For a firm split, set `"filename": "split/nite001.222.20260809"`.

## Config lookup

Landing ingest finds the **enabled config whose `inputFilenamePattern` matches**
the filename. Captured `{reportId}` must equal that config's `reportId`. Exactly
one such match is allowed; its `format` (CSV/TEXT/HTML/PDF) drives processing.
