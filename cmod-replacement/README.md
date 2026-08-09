# CMOD Replacement

Custom streaming replacement for IBM CMOD: onboard report formats via JSON, upload fixed-width clearing reports, split by firm, index metadata in **H2 in-memory**, and browse/download splits in the Navigator UI.

## Quick start

```bash
cd app
mvn spring-boot:run
```

Open **http://localhost:8080**

1. **Onboard config** — POS591 sample is preloaded; save or upload `../samples/pos591_config.json`
2. **Upload report** — use `../samples/pos591_multi_firm.txt`
3. **Processed files** — filter and download firm splits (`445`, `912`)

## Module layout

| Path | Purpose |
|------|---------|
| [`app/`](app/) | Spring Boot app (parser + H2 API + UI) |
| [`docs/`](docs/) | Architecture plan, state machine, contracts |
| [`samples/`](samples/) | POS591 config JSON + multi-firm text fixture |

## Stack

- Java 21 / Spring Boot 3.3
- H2 in-memory JPA repository
- Config-driven streaming splitter for **TEXT / HTML / PDF / CSV**
- Static Navigator UI (tabs: onboard · upload · processed)

See [`docs/PLAN.md`](docs/PLAN.md) for the longer-term GCS / Cloud Run roadmap.
