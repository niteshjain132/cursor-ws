# Streaming State Machine — POS591

## States

```text
                 ┌─────────────────┐
                 │ HEADER_SEARCH   │◄──────────────────────────────┐
                 └────────┬────────┘                               │
                          │ match POS591 + BUSINESS DATE           │
                          ▼                                        │
                 ┌─────────────────┐                               │
                 │ METADATA_       │◄──────────────┐               │
                 │ EXTRACTION      │               │               │
                 └────────┬────────┘               │               │
                          │ Firm / Exch / Profile  │               │
                          ▼                        │               │
                 ┌─────────────────┐               │               │
         ┌──────►│ RECORD_         │── new Firm ───┘               │
         │       │ BUFFERING       │                               │
         │       └────────┬────────┘                               │
         │                │ EOF or firm change                     │
         │                ▼                                        │
         │       ┌─────────────────┐                               │
         │       │ FLUSH_AND_SPLIT │── write GCS + metadata ───────┘
         │       └────────┬────────┘   (then METADATA if new firm
         │                │             else HEADER / DONE)
         └─ continue ─────┘
```

## Pseudocode

```text
state = HEADER_SEARCH
meta = empty
writer = null
pageCount = 0
recordCount = 0
subIdSeq = map firmId -> next int

for each line in stream(source):
  if state == HEADER_SEARCH:
    if matchesHeader(line):
      meta.reportId = "POS591"
      meta.businessDate = parseDate(line)
      state = METADATA_EXTRACTION
    continue

  if state == METADATA_EXTRACTION:
    if matchesFirmMetadata(line):
      meta.exchange, firmId, firmName, profile = extract(line)
      openGcsWriter(pathFor(meta, nextSubId(firmId)))
      state = RECORD_BUFFERING
      write(line)
    else if matchesHeader(line):
      # refresh date/page from repeated headers
      updateHeader(meta, line)
    continue

  if state == RECORD_BUFFERING:
    if matchesFirmMetadata(line) and firmIdChanged(line, meta.firmId):
      closeWriter(); saveMetadata(); resetCounters()
      state = METADATA_EXTRACTION
      # re-process this line in METADATA_EXTRACTION
      reprocess(line)
      continue

    if matchesHeader(line):
      pageCount = max(pageCount, pageFrom(line))
      updateHeader(meta, line)

    write(line)
    recordCount += 1 if looksLikeDataRow(line) else 0

# EOF
if writer open: closeWriter(); saveMetadata()
```

## Regex patterns

### Header

```regex
POS591
```

```regex
BUSINESS\s+DATE:\s*(\d{2}/\d{2}/\d{4})
```

```regex
PAGE:\s*(\d+)
```

Normalize `MM/DD/YYYY` → `YYYY-MM-DD` for storage and GCS path segments.

### Firm metadata line

```regex
Exch:\s*(\S+)\s+Firm:\s*(\d+)\s+(.+?)\s+Origin:\s*\S+\s+Position\s+ACC:\s*.+?\s+Profile:\s*(\S+)
```

Groups:

1. `exchange` (e.g. `CME`)
2. `firmId` (e.g. `445`)
3. `firmName` (e.g. `CANTOR FITZGERALD`) — trim trailing spaces
4. `profile` (e.g. `ZPLUS`)

### Totals / separators (informational; do not change firm)

```regex
^\*{3}\s*(CONTRACT|PRODUCT)\s+TOTALS\s*\*{3}
```

```regex
^-{5,}
```

## Memory bounds

| Resource | Bound |
|----------|-------|
| Line buffer | one line (e.g. 8–64 KB max line length) |
| Write buffer | 256 KB–1 MB before GCS channel flush |
| Firm accumulation | **none** — stream through open channel |
| Metadata | O(1) current + O(firms) for subId sequence if needed |

## Error handling

| Condition | Action |
|-----------|--------|
| EOF with open writer | Flush + save metadata |
| Firm metadata before any header | Ignore / count as `HEADER_SEARCH` miss |
| Unparseable date | Fail job for that object; dead-letter copy |
| GCS write failure | Abort current firm; retryable job with checkpoint (phase 4) |

## Test cases (samples)

1. Single firm, single page.
2. Two firms, shared business date — expect two GCS objects + two metadata rows.
3. Same firmId appears twice non-contiguously — expect two `subId`s (`0001`, `0002`).
4. Repeated headers with increasing `PAGE` — `pageCount` = max page seen.
5. Totals lines do not trigger split.
