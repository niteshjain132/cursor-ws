# API

Implemented as Spring Boot module [`../app/`](../app/).

- H2 in-memory `MetadataRepository` (JPA)
- `/api/configs` — JSON report onboarding
- `/api/ingest` — upload + split
- `/api/splits` — filter/download processed files

Run: `cd ../app && mvn spring-boot:run`
