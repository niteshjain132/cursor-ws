# API & Metadata Contract

## Report metadata (domain)

```json
{
  "id": "a1b2c3d4-e5f6-7890-abcd-ef1234567890",
  "reportId": "POS591",
  "businessDate": "2026-06-05",
  "exchange": "CME",
  "firmId": "445",
  "firmName": "CANTOR FITZGERALD",
  "profile": "ZPLUS",
  "gcsPath": "gs://clearing-reports/POS591/2026/06/05/firm_445/0001.txt",
  "pageCount": 12,
  "recordCount": 1840,
  "sourceObject": "gs://clearing-reports/landing/raw/2026/06/05/pos591_full.txt",
  "createdAt": "2026-06-06T01:15:00Z"
}
```

## `MetadataRepository` (Java sketch)

```java
public interface MetadataRepository {
  ReportMetadata save(ReportMetadata metadata);
  Optional<ReportMetadata> findById(String id);
  Page<ReportMetadata> search(ReportSearchCriteria criteria, Pageable pageable);
}

public record ReportSearchCriteria(
    String reportId,
    String firmId,
    String exchange,
    LocalDate businessDateFrom,
    LocalDate businessDateTo
) {}
```

Dynamic filters: only non-null criteria fields are applied (AND).

## REST endpoints

### Search

`GET /api/reports/search`

Query params:

| Param | Type | Required |
|-------|------|----------|
| `reportId` | string | no |
| `firmId` | string | no |
| `exchange` | string | no |
| `businessDate` | `YYYY-MM-DD` | no (exact; or use from/to) |
| `businessDateFrom` | `YYYY-MM-DD` | no |
| `businessDateTo` | `YYYY-MM-DD` | no |
| `page` | int | no (default 0) |
| `size` | int | no (default 50) |

Response `200`:

```json
{
  "content": [ /* ReportMetadata[] */ ],
  "page": 0,
  "size": 50,
  "totalElements": 1,
  "totalPages": 1
}
```

### Detail

`GET /api/reports/{id}` → `200` ReportMetadata | `404`

### Download URL

`GET /api/reports/{id}/download-url`

Response:

```json
{
  "url": "https://storage.googleapis.com/...",
  "expiresAt": "2026-06-06T01:30:00Z",
  "gcsPath": "gs://clearing-reports/POS591/2026/06/05/firm_445/0001.txt"
}
```

### Preview URL

`GET /api/reports/{id}/preview-url` — same shape; `Content-Disposition: inline` when signing if supported.

## Error model

```json
{
  "timestamp": "2026-06-06T01:20:00Z",
  "status": 404,
  "error": "Not Found",
  "message": "Report metadata not found: {id}",
  "path": "/api/reports/{id}"
}
```

## Navigator UI mapping

| UI column | Field |
|-----------|-------|
| Report ID | `reportId` |
| Firm ID | `firmId` |
| Firm Name | `firmName` |
| Exchange | `exchange` |
| Business Date | `businessDate` |
| Download | button → `download-url` |
