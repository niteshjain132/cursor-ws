# GCS Layout

## Buckets

Recommend one bucket (or separate landing vs serving):

- `gs://<org>-clearing-reports`

## Paths

### Landing (raw ingest)

```text
landing/raw/{yyyy}/{mm}/{dd}/{originalFilename}
```

### Split outputs (searchable / downloadable)

```text
{reportId}/{yyyy}/{mm}/{dd}/firm_{firmId}/{subId}.txt
```

Example:

```text
gs://clearing-reports/POS591/2026/06/05/firm_445/0001.txt
gs://clearing-reports/POS591/2026/06/05/firm_445/0002.txt
gs://clearing-reports/POS591/2026/06/05/firm_912/0001.txt
```

### Dead letters

```text
deadletter/{yyyy}/{mm}/{dd}/{originalFilename}.{reason}.txt
```

## Naming rules

- `{yyyy}/{mm}/{dd}` derived from `businessDate`, not ingest clock.
- `firm_{firmId}` zero-padded only if product standard requires; default: raw id (`firm_445`).
- `{subId}` zero-padded 4 digits, monotonic per (`reportId`, `businessDate`, `firmId`) within one parse job.
- Object content-type: `text/plain; charset=utf-8`.

## IAM (sketch)

| Principal | Roles |
|-----------|-------|
| Parser job SA | `storage.objectCreator` / `objectViewer` on landing + splits |
| API SA | `storage.objectViewer` + ability to sign blobs (or IAM signBlob) |
| Humans | no direct object ACLs; access via signed URLs only |
