# SAFAR v3.3 — Six Persona Workspaces, Studio Design System & Backend Production Optimization Spec

**Date:** 2026-12-31  
**Status:** Approved for Production Implementation  
**Scope:** Full Frontend Persona Workspace Separation (`TOURIST`, `BOOTH`, `POLICE`, `HOTEL`, `CAB`, `BIKE`) + Studio Token System + Live Webcam QR + Single-Call Polymorphic `/api/workspace/bootstrap` + Sub-Role `403` RBAC + Zero-N+1 Batch Queries + `V72__perf_indexes.sql` + Gzip/Hikari Tuning.

---

## 1. Six Isolated User Workspaces

| Login | Role / Sub-Role | Home Route | Allowed Routes | Blocked Cross-Subrole Endpoints (`403`) |
|---|---|---|---|---|
| `tourist1` | `TOURIST` / `null` | `/tourist/explore` | `/tourist/explore` | `/api/operator/**`, `/api/safety/**` |
| `booth1` | `SAFETY` / `BOOTH` | `/safety/booth` | `/safety/booth` | `/api/safety/{incidents,trips,risk-zones,blockchain,anomaly,revenue}/**` |
| `police1` | `SAFETY` / `POLICE` | `/safety/map` | `/safety/map`, `/safety/incidents`, `/safety/audit`, `/safety/revenue` | `POST`/`PATCH` `/api/safety/booth/**` |
| `hotel1` | `OPERATOR` / `HOTEL` | `/operator/verify` | `/operator/verify`, `/operator/form3/:code`, `/operator/listings`, `/operator/payouts` | `/api/operator/trips/**`, `/api/operator/otp/**`, creating `CAB`/`BIKE` listings |
| `cab1` | `OPERATOR` / `CAB` | `/operator/trips` | `/operator/trips`, `/operator/verify`, `/operator/listings`, `/operator/payouts` | `/api/operator/form3/**`, `/api/operator/otp/**`, creating `HOTEL`/`TOUR`/`BIKE` listings |
| `bike1` | `OPERATOR` / `BIKE` | `/operator/verify` | `/operator/verify`, `/operator/listings`, `/operator/payouts` | `/api/operator/trips/**`, `/api/operator/form3/**`, creating `HOTEL`/`TOUR`/`CAB` listings |

---

## 2. Studio Visual Design Token System

- **Typography:**
  - Display: `Plus Jakarta Sans` (`700`/`800`, `-0.025em` letter-spacing)
  - Body & Controls: `DM Sans` (`400`/`500`/`600`)
  - Monospace / Data / Currency / Crypto: `JetBrains Mono` (`500`/`700`, `font-variant-numeric: tabular-nums`)
- **Context-Matched Workspace Palettes (`[data-workspace]`):**
  - `POLICE` (Dark Tactical Command Deck): Canvas `#0B111E`, Panel `#121B2E`, Elevated `#18243C`, Border `#223252`, Text `#F1F5F9`, Muted `#94A3B8`, Accent `#0EA5E9`, Verified `#10B981`, Critical `#EF4444`.
  - `TOURIST` (Meghalaya Highland Travel): Canvas `#F3F6F4`, Surface `#FFFFFF`, Alt `#E7EFEA`, Text `#10201D`, Muted `#4A635D`, Brand `#0B4F4A`, Accent `#C87D18`.
  - `BOOTH` / `HOTEL` / `CAB` / `BIKE` (High-Contrast Operational Desks): Canvas `#F5F7FA`, Surface `#FFFFFF`, Persona Header Accents (`BOOTH` `#1E3A8A`, `HOTEL` `#7C2D12`, `CAB` `#0369A1`, `BIKE` `#B45309`).
- **Signature Interactive Surfaces:**
  - `TOURIST`: Sovereign Meghalaya Digital Tourist Pass card with holographic security band + scannable QR, escrow protection stepper on bookings, floating 1-Thumb SOS pill.
  - `HOTEL` / `CAB` / `BIKE`: Sub-role-specific `/operator/verify` console with live `html5-qrcode` webcam/image scanner (`HOTEL` check-in + Form III handoff; `CAB` boarding + route dispatch handoff; `BIKE` 2-step QR + 6-digit OTP escrow unlock stepper).
  - `POLICE`: 70/30 Tactical Command Deck with live HUD telemetry strip, slide-over Coercion Console, dark ledger & visual commission distribution bars, and `@media print` white-paper GST Tax Invoice override.

---

## 3. Backend Optimization & Response Isolation

1. **Polymorphic `GET /api/workspace/bootstrap` (`com.safar.common`):**
   - Returns `WorkspaceBootstrapDto` tailored strictly to the caller's `(role, subRole)`: persona ID, theme token, title/subtitle, homeRoute, allowed navigation items, operator organization metadata (only for `OPERATOR`), allowed listing categories, default verification action, and persona-scoped live metrics.
2. **Batch Zero-N+1 Query Elimination:**
   - `TouristLookupService.findByIds(Set<UUID>)` -> single `WHERE id IN (...)` batch fetch used by `IncidentServiceImpl.listIncidentsForSafety` and `SafetyTripTelemetryController.listActiveTripsForMap`.
   - `BookingQueryService.findByIds(Set<UUID>)` -> single batch booking + listing fetch used by `RevenueService.listAllSettlements` and `getOperatorPayoutDashboard`.
   - `TripQueryService.getTelemetrySnapshots(Set<UUID>)` -> batch ping aggregation for `SafetyTripTelemetryController.listActiveTripsForMap`.
3. **Database & Runtime Performance (`V72__perf_indexes.sql` + `application.yml`):**
   - Composite indexes on `bookings(tourist_id, created_at DESC)`, `bookings(org_id, created_at DESC)`, `trips(status, started_at DESC)`, `settlements(status, updated_at DESC)`, and `verification_logs(tourist_id, action_type, result_valid, verified_at DESC)`.
   - HTTP Gzip compression enabled (`>= 1024` bytes) + HikariCP prepared-statement & batch-insert optimizations (`prepareThreshold=3`, `reWriteBatchedInserts=true`, Hibernate JDBC `batch_size=25`).
