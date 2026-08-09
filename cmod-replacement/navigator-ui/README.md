# Navigator Search UI

Search table for split clearing reports.

## Planned UI

**Filters:** Report ID, Firm ID, Exchange, Business Date.

**Table columns:** Report ID | Firm ID | Firm Name | Exchange | Business Date | Download

Download calls `GET /api/reports/{id}/download-url` and opens the signed GCS URL.

## Planned stack

- Vite + React + TypeScript
- Thin API client wrapping search + download-url

## Wire to API

See [`../docs/API_CONTRACT.md`](../docs/API_CONTRACT.md). Design notes in [`../docs/PLAN.md`](../docs/PLAN.md) §8.
