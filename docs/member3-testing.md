# Member 3 — Day 1 Tracking Report & Testing Checklist

## 1. Files Created & Modified

### Android (`android/`)
- Modified: `android/app/build.gradle` (added `buildConfig`, `BASE_URL` debug/release fields, `zxing-android-embedded:4.3.0`)
- Modified: `android/app/src/main/AndroidManifest.xml` (added `ACCESS_NETWORK_STATE`, removed `usesCleartextTraffic` in favor of `network_security_config.xml`)
- Modified: `android/app/src/main/res/xml/network_security_config.xml` (debug/local HTTP config)
- Created: `android/app/src/main/res/layout/activity_main_nav.xml`, `android/app/src/main/res/menu/bottom_nav_menu.xml`
- Modified: `android/app/src/main/java/com/safar/MainNavActivity.java` (4 navigation slots: Digital ID, Trip, SOS, Alerts)
- Created: `android/app/src/main/java/com/safar/PlaceholderSlotFragment.java`
- Modified: `android/app/src/main/java/com/safar/tracking/LocationPing.java` (added `tripId`, `accuracyM`, `speedMps`)
- Modified: `android/app/src/main/java/com/safar/data/model/LocationPingRequest.java` (`clientPingId`, `tripId`, `lat`, `lng`, `accuracyM`, `speedMps`, ISO-8601 `recordedAt`)
- Modified: `android/app/src/main/java/com/safar/data/api/LocationBatchBody.java` (`pings` list)
- Modified: `android/app/src/main/java/com/safar/data/api/RetrofitClient.java` (configurable LAN URL via `SharedPreferences`, defaulting to `BuildConfig.BASE_URL`)
- Modified: `android/app/src/main/java/com/safar/data/database/OfflinePingQueue.java`, `AppDatabase.java` (Room schema v2 with `tripId`, `accuracyM`, `speedMps`)
- Modified: `android/app/src/main/java/com/safar/tracking/TrackingManager.java` (`NetworkHelper.isOnline()` check, 50-ping batch flush loop)
- Modified: `android/app/src/main/java/com/safar/tracking/LocationTrackingService.java` (duplicate-service guard, `accuracyM`/`speedMps` capture, `onLocationAvailability` handling)
- Modified: `android/app/src/main/java/com/safar/utils/PermissionHelper.java` (background location, notification, and location-enabled checks)
- Modified: `android/app/src/main/java/com/safar/trip/TripTrackingFragment.java`, `android/app/src/main/res/layout/fragment_trip_tracking.xml` (LAN URL input, permissions, flush button, OEM battery optimization shortcut)

### Backend (`backend/`)
- Modified: `backend/src/main/resources/db/migration/V30__tracking.sql` (`trips`, `location_pings` with `accuracy_m` & `speed_mps`, `risk_zones`, GIST indexes)
- Modified: `backend/src/main/java/com/safar/trip/dto/LocationBatchRequest.java` (`pings` list, size 1..50)
- Modified: `backend/src/main/java/com/safar/trip/dto/LocationPingRequest.java` (`clientPingId`, `tripId`, `lat`, `lng`, `accuracyM`, `speedMps`, `recordedAt`)
- Modified: `backend/src/main/java/com/safar/trip/entity/LocationPing.java`
- Modified: `backend/src/main/java/com/safar/trip/service/LocationService.java` (sorts by `recordedAt`, JTS `Point(lng, lat)` with SRID 4326, idempotency via `existsByClientPingId` + `DataIntegrityViolationException`)
- Modified: `backend/src/main/java/com/safar/trip/controller/LocationController.java` (returns `received`, `saved`, `duplicates`; safe `@ExceptionHandler`s)
- Verified Day 1 stub: `backend/src/main/java/com/safar/trip/service/TripQueryService.java`, `TripQueryServiceImpl.java`

### React (`web/`)
- Modified: `web/src/components/RouteLayer.jsx` (trip status color & popup)
- Modified: `web/src/components/RiskZoneLayer.jsx` (severity in popup)
- Modified: `web/src/pages/operator/OperatorTripsPage.jsx` (loading state, refresh button, risk zone count)

### Automated Tests (`backend/src/test/java/com/safar/trip/`)
- Created: `service/LocationServiceTest.java`
- Created: `controller/LocationControllerValidationTest.java`
- Created: `service/TripQueryServiceImplTest.java`
- Created: `repository/LocationPingConstraintIntegrationTest.java` (`@Tag("integration")`)

---

## 2. API Contract (`POST /api/tourist/locations`)

Request:
```json
{
  "pings": [
    {
      "clientPingId": "8f02b91d-0b37-4b4f-a8d8-3e0f8ed3a0e1",
      "tripId": null,
      "lat": 25.5788,
      "lng": 91.8933,
      "accuracyM": 10.5,
      "speedMps": 5.2,
      "recordedAt": "2026-12-23T10:00:00Z"
    }
  ]
}
```

Response (`202 Accepted`):
```json
{
  "received": 1,
  "saved": 1,
  "duplicates": 0
}
```

---

## 3. Build & Test Status (Honest Results)

- **Backend Maven build/tests (`./mvnw test`)**: **NOT EXECUTED** — `backend/pom.xml`, `mvnw`/`mvnw.cmd`, `application.yml`, and `SecurityConfig.java` are not present in this standalone package and must not be created here.
- **PostGIS integration test (`LocationPingConstraintIntegrationTest`)**: **NOT EXECUTED** — requires the root `SAFAR` `pom.xml`, `application.yml`, and a running PostgreSQL/PostGIS instance.
- **Android Gradle build (`gradlew.bat assembleDebug`)**: **NOT EXECUTED** — `android/gradlew.bat` and Android SDK (`%LOCALAPPDATA%\Android\Sdk`) are not present in this environment.
- **Physical phone 5-minute locked-screen GPS test**: **NOT VERIFIED** (requires Android device + running backend + PostGIS).

---

## 4. Physical Android Device Test Checklist (`NOT VERIFIED`)
1. Connect Android phone to the same hotspot/LAN as the laptop.
2. Start PostgreSQL/PostGIS and verify `CREATE EXTENSION IF NOT EXISTS postgis;` and `V30__tracking.sql`.
3. Start Spring Boot backend and allow port `8080` through Windows Firewall.
4. Install and launch the Android app (`assembleDebug`).
5. Enter `http://<laptop-lan-ip>:8080/` in the Trip tab and tap **Save Backend URL**.
6. Grant location (`Allow all the time`), notification permissions, and disable battery optimization via **Battery Optimization Settings**.
7. Tap **Start tracking** and lock the phone screen for 5 minutes.
8. Verify in PostgreSQL:
   ```sql
   SELECT client_ping_id, recorded_at, accuracy_m, speed_mps, ST_AsText(location), ST_SRID(location)
   FROM location_pings ORDER BY recorded_at DESC LIMIT 25;

   SELECT client_ping_id, COUNT(*)
   FROM location_pings GROUP BY client_ping_id HAVING COUNT(*) > 1;

   SELECT indexname FROM pg_indexes
   WHERE tablename IN ('location_pings', 'risk_zones');
   ```
   Expected: ~20 records, 0 duplicate `client_ping_id` rows, no gaps > 30 seconds.

---

## 5. Remaining Integration Requirements for Root `SAFAR` Repo
1. Copy/merge `android/`, `backend/`, `web/`, and `docs/member3-testing.md` into the root `SAFAR` repository on branch `block/3-tracking`.
2. Reconcile `V30__tracking.sql`, `TripQueryService` DTO package/fields, and `trackingConsent` / JWT security rules against `PRD.md` and `SecurityConfig.java`.
3. Run `./mvnw clean test` in `backend/` and `gradlew.bat assembleDebug` in `android/`.
