# Python extraction sidecar (HTML / PDF)

FastAPI service that extracts text lines from complex HTML/PDF reports for the
Java 21 Spring Boot splitter (Project Loom calls this over HTTP).

## Run

```bash
cd cmod-replacement/sidecar
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
uvicorn app.main:app --host 0.0.0.0 --port 8091
```

Health: http://localhost:8091/health

## Wire into Spring

In `app/src/main/resources/application.yml`:

```yaml
cmod:
  sidecar:
    enabled: true
    base-url: http://localhost:8091
```

Then restart Spring. HTML/PDF ingest will prefer the sidecar; on failure it falls
back to the in-process Java extractors (Jsoup / PDFBox).

## API

`POST /extract` multipart:

| Field | Value |
|-------|--------|
| `format` | `HTML` or `PDF` |
| `file` | uploaded bytes |

Response:

```json
{ "format": "HTML", "lines": ["..."], "engine": "beautifulsoup4" }
```
