# Samples

| File | Description |
|------|-------------|
| `pos591_config_text.json` | Onboard POS591 for **TEXT** only |
| `pos591_config_html.json` | Onboard POS591 for **HTML** only |
| `pos591_config_pdf.json` | Onboard POS591 for **PDF** only |
| `pos591_config_csv.json` | Onboard POS591 for **CSV** only |
| `pos591_multi_firm.txt` | Fixed-width TEXT — firms 445 + 912 |
| `pos591_multi_firm.html` | Same report embedded in HTML `<pre>` |
| `pos591_multi_firm.csv` | Tabular CSV with firm_* columns |

**Rule:** one config = one `(reportId, format)` pair. Do not put multiple formats on a single report ID config.
