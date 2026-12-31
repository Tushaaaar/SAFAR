# Six Persona Workspaces & Backend Production Optimization Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Deliver 6 strictly isolated, studio-designed persona workspaces (`tourist1`, `booth1`, `police1`, `hotel1`, `cab1`, `bike1`) backed by a single-call polymorphic `/api/workspace/bootstrap` API, server-side sub-role `403` RBAC, zero-N+1 batch queries, `V72` composite indexes, and Gzip/Hikari production tuning.

**Architecture:** Spring Security enforces `SUBROLE_*` authorities directly in `SecurityConfig`, while `WorkspaceBootstrapController` aggregates persona-scoped metadata and KPIs solely through the 6 canonical cross-block interfaces (`AGENTS.md` §3.2). On the React 19 frontend, `AuthContext` loads `/api/workspace/bootstrap`, mounts a `[data-workspace]` studio token shell with sub-role `ProtectedRoute` guards, and renders tailored operational consoles per sub-role.

**Tech Stack:** Java 25, Spring Boot 4.1.4, Jackson 3 (`tools.jackson.*`), PostGIS 18-3.6, Flyway (`V72`), React 19, Vite 8.4, `html5-qrcode`, `qrcode.react`, `react-leaflet` 5.

**Spec:** `docs/superpowers/specs/2026-12-31-persona-workspaces-and-backend-optimization-design.md`

## Global Constraints

- Follow `AGENTS.md` §1 Block Ownership strictly across `block/1-identity` .. `block/5-trust-ai`.
- Use `@MockitoBean` and `org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc` (Spring Boot 4.1.4).
- Never import another block's JPA repository or entity; cross-block calls use only the 6 interfaces in `PRD.md` §5.1.
- Preserve all 12 canonical route paths and all `P1`–`P16` proof invariants.

---

### Task 1: Backend Sub-Role `403` Guards, Polymorphic `/api/workspace/bootstrap`, Gzip/Hikari & Batch Zero-N+1 Queries

**Files:**
- Modify: `backend/src/main/resources/application.yml`
- Modify: `backend/src/main/java/com/safar/config/SecurityConfig.java`
- Modify: `backend/src/main/java/com/safar/touristid/TouristLookupService.java`
- Modify: `backend/src/main/java/com/safar/touristid/DefaultTouristLookupService.java`
- Modify: `backend/src/main/java/com/safar/touristid/TouristProfileRepository.java`
- Create: `backend/src/main/java/com/safar/marketplace/OperatorOrgSummaryView.java`
- Modify: `backend/src/main/java/com/safar/marketplace/BookingQueryService.java`
- Modify: `backend/src/main/java/com/safar/marketplace/BookingQueryServiceImpl.java`
- Modify: `backend/src/main/java/com/safar/marketplace/MarketplaceService.java`
- Modify: `backend/src/main/java/com/safar/marketplace/MarketplaceListingController.java`
- Modify: `backend/src/main/java/com/safar/trip/LocationPingRepository.java`
- Modify: `backend/src/main/java/com/safar/trip/TripQueryService.java`
- Modify: `backend/src/main/java/com/safar/trip/TripQueryServiceImpl.java`
- Modify: `backend/src/main/java/com/safar/trip/SafetyTripTelemetryController.java`
- Modify: `backend/src/main/java/com/safar/incident/IncidentServiceImpl.java`
- Modify: `backend/src/main/java/com/safar/billing/RevenueService.java`
- Create: `backend/src/main/resources/db/migration/V72__perf_indexes.sql`
- Create: `backend/src/main/java/com/safar/common/WorkspaceBootstrapDto.java`
- Create: `backend/src/main/java/com/safar/common/WorkspaceBootstrapService.java`
- Create: `backend/src/main/java/com/safar/common/WorkspaceBootstrapController.java`
- Test: `backend/src/test/java/com/safar/auth/PersonaIsolationAndBootstrapTest.java`

- [ ] **Step 1:** Write `PersonaIsolationAndBootstrapTest.java` asserting sub-role `403` isolation (`booth1` blocked from `/api/safety/revenue/summary`; `police1` blocked from `POST /api/safety/booth/tourists`; `hotel1` blocked from `/api/operator/trips`; `cab1` blocked from `/api/operator/form3/SAFAR-2026-0001`; `bike1` blocked from `/api/operator/trips`) and distinct `/api/workspace/bootstrap` responses for all 6 personas.
- [ ] **Step 2:** Run `mvn test -Dtest=PersonaIsolationAndBootstrapTest` and verify RED failure (`404` on `/api/workspace/bootstrap` and missing sub-role `403` rules).
- [ ] **Step 3:** Implement `SecurityConfig` sub-role matchers, `WorkspaceBootstrapController`/`Service`/`Dto`, operator category validation, batch `findByIds` / `getTelemetrySnapshots` zero-N+1 methods, `V72__perf_indexes.sql`, and Gzip/Hikari settings in `application.yml`.
- [ ] **Step 4:** Run full backend `mvn test` suite and verify 100% GREEN (`0` failures).

---

### Task 2: Studio Token System, Toast/Webcam Components & 6 Isolated Frontend Persona Workspaces

**Files:**
- Modify: `web/index.html`
- Modify: `web/src/styles.css`
- Create: `web/src/components/ToastHost.jsx`
- Create: `web/src/components/QrCameraScanner.jsx`
- Modify: `web/src/auth/AuthContext.jsx`
- Modify: `web/src/auth/ProtectedRoute.jsx`
- Modify: `web/src/components/Navbar.jsx`
- Modify: `web/src/App.jsx`
- Modify: `web/src/pages/LoginPage.jsx`
- Modify: `web/src/pages/safety/BoothIssuePage.jsx`
- Modify: `web/src/pages/tourist/TouristExplorePage.jsx`
- Modify: `web/src/pages/operator/VerifyTouristPage.jsx`
- Modify: `web/src/pages/operator/Form3Page.jsx`
- Modify: `web/src/pages/operator/OperatorListingsPage.jsx`
- Modify: `web/src/pages/operator/CabTripsPage.jsx`
- Modify: `web/src/pages/safety/LiveCommandMapPage.jsx`
- Modify: `web/src/pages/safety/IncidentsLogPage.jsx`
- Modify: `web/src/components/IncidentDrawer.jsx`
- Modify: `web/src/pages/safety/AuditAnalyticsPage.jsx`
- Modify: `web/src/pages/safety/RevenueDashboardPage.jsx`
- Modify: `web/src/pages/operator/OperatorPayoutsPage.jsx`
- Modify: `web/tests/gateG2RoutesAndMath.test.mjs`

- [ ] **Step 1:** Extend `web/tests/gateG2RoutesAndMath.test.mjs` with RED assertions for `getHomeRouteForUser` across all 6 personas (`booth1 -> /safety/booth`, `police1 -> /safety/map`, `cab1 -> /operator/trips`, `hotel1 -> /operator/verify`, `bike1 -> /operator/verify`, `tourist1 -> /tourist/explore`), `[data-workspace]` studio themes in `styles.css`, and `QrCameraScanner` (`html5-qrcode`) integration.
- [ ] **Step 2:** Run `node --test web/tests/gateG2RoutesAndMath.test.mjs` and verify RED failure.
- [ ] **Step 3:** Implement typography (`Plus Jakarta Sans` + `DM Sans` + `JetBrains Mono`), `[data-workspace]` token palettes, `ToastHost`, `QrCameraScanner`, sub-role `AuthContext` + `ProtectedRoute` + `Navbar`, and all 12 studio-redesigned persona pages.
- [ ] **Step 4:** Run `scripts/run-proof-suite.ps1` (Maven + Node Gate G2/G3 + Vite 8 production build) and verify 100% GREEN.
- [ ] **Step 5:** Restart live local backend & frontend servers, probe `/api/workspace/bootstrap` across personas, commit & merge Blocks 1–5 into `main`, push to GitHub, and verify GitHub Actions CI green.
