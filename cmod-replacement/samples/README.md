# Samples

| File | Description |
|------|-------------|
| `pos591_config_text.json` | Onboard POS591 for **TEXT** only |
| `pos591_config_html.json` | Onboard POS591 for **HTML** only |
| `pos591_config_pdf.json` | Onboard POS591 for **PDF** only |
| `pos591_config_csv.json` | Onboard POS591 for **CSV** only (`splitColumnName` + filename pattern) |
| `fcm001_config_pdf.json` | Onboard FCM001 PDF with dynamic `triggers{}` (named firm fields + optional `pdfRegion`) |
| `nite001_config_csv.json` | Onboard NITE001 CSV with `inputFilenamePattern` ending in `.csv` |
| `pos591_multi_firm.txt` | Fixed-width TEXT — firms 445 + 912 |
| `pos591_multi_firm.html` | Same report embedded in HTML `<pre>` |
| `pos591_multi_firm.csv` | Tabular CSV — split by `firm_id` |
| `fcm001_multi_firm.txt` | FCM001-style multi-firm extract (firms 001 + 445) used to build/test PDF splits |
| `NITE001.NASDAQ.20260809.ready` | Extensionless landing sample (default pattern) |
| `NITE001.test.20260809.ready.csv` | Landing sample matching NITE001's `.csv` pattern |

**Rule:** one config = one `(reportId, format)` pair. Do not put multiple formats on a single report ID config.

Landing filenames must match that config's `inputFilenamePattern`.

For the real CME download `FCM001.CME.20260810.pdf`, rename to `FCM001.CME.20260810.ready.pdf` (add `.ready` before `.pdf`) so it matches the seeded FCM001 pattern. If the extracted firm/header wording differs from `fcm001_multi_firm.txt`, adjust `triggers` in the onboard JSON (patterns / `fields` / `pdfRegion`) — do not change Java group order.