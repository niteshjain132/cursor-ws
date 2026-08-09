# Parser

Implemented inside the Spring Boot app:

`app/src/main/java/com/nitesh/cmod/parser/`

- `StreamingReportSplitter` — line-by-line state machine
- `ReportSplitRunner` — compiles onboarded JSON regex config and streams splits to disk

See [`../app/README.md`](../app/README.md) and [`../docs/STATE_MACHINE.md`](../docs/STATE_MACHINE.md).
