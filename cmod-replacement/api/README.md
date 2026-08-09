# Search API (Spring Boot)

Metadata search + GCS signed URL generation for the Navigator UI.

## Planned package layout

```text
api/
  src/main/java/com/nitesh/cmod/
    CmodApiApplication.java
    domain/ReportMetadata.java
    domain/ReportSearchCriteria.java
    repository/MetadataRepository.java
    repository/JdbcMetadataRepository.java
    gcs/SignedUrlService.java
    api/ReportController.java
  src/main/resources/application.yml
```

## Endpoints

| Method | Path | Purpose |
|--------|------|---------|
| GET | `/api/reports/search` | Dynamic search |
| GET | `/api/reports/{id}` | Detail |
| GET | `/api/reports/{id}/download-url` | Signed download URL |
| GET | `/api/reports/{id}/preview-url` | Signed preview URL |

Contract: [`../docs/API_CONTRACT.md`](../docs/API_CONTRACT.md).

## Dependencies (planned)

- Spring Boot 3.x Web
- Spring Data JDBC / JPA + Postgres
- Google Cloud Storage client (sign V4 URLs)
