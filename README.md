# Devices API

Initial project scaffold for a Java REST API that will manage persistent device resources.

## Status

This is an AI-assisted starter scaffold, not the finished implementation. No device entity, repository, CRUD endpoint, filtering, business validation, database migration, API documentation or container deployment has been implemented yet. The initial smoke test only checks application startup.

## Requirements

- JDK 21 or newer
- Apache Maven 3.9 or newer

## Build and run

From the directory containing `pom.xml`:

```bash
mvn clean verify
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

For Windows PowerShell, quote the profile argument:

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=local"
```

The local profile uses a file-backed H2 database at `./data/devices.mv.db`. No separate database installation is needed for local development. The default profile is configured for PostgreSQL, using the `DB_URL`, `DB_USER` and `DB_PASSWORD` environment variables.

Check application health at http://localhost:8080/actuator/health. Device endpoints do not exist yet.

## Project structure

- `api`: HTTP controllers, request/response models and error handling
- `application`: application service and transaction boundaries
- `domain`: domain model and business rules
- `persistence`: database repository interfaces
- `src/main/resources/db/migration`: future Flyway SQL migrations
- `src/test/java`: startup check and future automated tests

## Implementation checklist

- [ ] Define the device model, states and database schema.
- [ ] Implement repository and persistence operations.
- [ ] Implement create and read operations.
- [ ] Implement full and partial update operations.
- [ ] Implement filtering by brand and state.
- [ ] Enforce immutable creation time and protect in-use devices.
- [ ] Implement device deletion and consistent error responses.
- [ ] Add domain and database-backed integration tests.
- [ ] Document the API, containerize the service, and verify deployment.
- [ ] Update documentation with actual test results and limitations.

The development checklist is an initial planning guide. Replace or update it as implementation progresses.
