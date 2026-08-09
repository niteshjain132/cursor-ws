# Parser

Streaming fixed-width POS591 splitter.

## Planned contents

```text
parser/
  java/          # production state-machine (Java 17)
  python/        # optional reference implementation
  README.md
```

## Responsibilities

- Line-by-line read (never load full 2–10 GB file).
- State machine: `HEADER_SEARCH` → `METADATA_EXTRACTION` → `RECORD_BUFFERING` → `FLUSH_AND_SPLIT`.
- Regex extract of report id, business date, page, exch, firmId, firmName, profile.
- Stream write to GCS path `POS591/YYYY/MM/DD/firm_{id}/{subId}.txt`.
- Emit metadata for `MetadataRepository`.

See [`../docs/STATE_MACHINE.md`](../docs/STATE_MACHINE.md) and [`../docs/PLAN.md`](../docs/PLAN.md).

## Local test (future)

```bash
# Java (planned)
./gradlew :parser:test

# Against sample
java -jar parser.jar --input ../samples/pos591_multi_firm.txt --out /tmp/splits
```

Expected for sample: firm `445` (pages 1–2) and firm `912` (page 3) → two output files.
