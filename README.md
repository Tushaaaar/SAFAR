# SAFAR — Member 3, Day 1 (Tracking Foundation)

This package contains the Member 3 Day 1 starter implementation for Android GPS tracking,
backend location ingestion, PostGIS migration, and operator map components.

## Important integration notes
- This is a feature package, not a replacement for the SAFAR repository.
- Merge these files into the matching folders of the shared SAFAR repository.
- Keep the repository's existing root `pom.xml`, Spring Boot application class,
  `application.yml`, security configuration, shared Gradle settings, and other
  members' migrations. Do not overwrite them.
- Confirm the exact API schema, entity names, and database constraints against the
  repository's `PRD.md` before merging. The DTO contract here is a Day 1 starter.
- Migration is named `V30__tracking.sql`; confirm V30 is the next free migration
  version before applying it.
- The Android app uses package `com.safar`, Java 17 source compatibility, minSdk 26,
  compileSdk 36. Ensure the installed Android SDK and project AGP support these values.
- The web components use React Leaflet. Add `react-leaflet` and `leaflet` to the
  existing web app only if they are not already installed.

## Android configuration
Open `android/` as an Android Studio project if this folder is used standalone.
Set `BASE_URL` in `RetrofitClient.java` to the reachable backend URL. For emulator,
`10.0.2.2` usually maps to the host machine; for a physical phone, use the computer's
LAN IP and ensure both devices can reach each other. Do not ship cleartext HTTP in production.

## Backend integration
Copy `backend/src/main/java/com/safar/...` into the existing backend source tree and
the SQL migration into `src/main/resources/db/migration/`. This feature expects Spring
Boot Web, Validation, Data JPA, Hibernate Spatial/JTS, Flyway, and PostgreSQL/PostGIS.
The entity mapping uses JTS geometry. Adapt package names and existing shared entities
to the actual repository before compiling.

## Day 1 verification
1. Android: `gradlew.bat assembleDebug` (Windows) or `./gradlew assembleDebug`.
2. Backend: from the existing backend module, `./mvnw test` (or `mvn test`).
3. Apply migration only to a disposable/dev PostGIS database first.
4. Test POST `/api/tourist/locations` with a valid location payload.
5. Physical device testing is required to verify screen-off/background tracking.
