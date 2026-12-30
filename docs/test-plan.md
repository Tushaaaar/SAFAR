# SAFAR v3.3 — 16-Point Proof Pack (`P1`–`P16`) & Cross-OS Test Plan

## 1. Automated One-Command Verification
Run the full local Gate G1 + Gate G2 + Gate G3 suite from the repository root:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\run-proof-suite.ps1
```

On GitHub Actions CI (`.github/workflows/ci.yml`), every push and pull request executes:
1. **Backend Maven Test (`Java 25 + imresamu/postgis:18-3.6-bookworm`):** Runs Flyway `V01..V71` + `R__seed_demo.sql` (`-- seed-revision: 3`) and all 49 JUnit 5, MockMvc, Security, Crypto, Double-Entry Ledger, and PostgreSQL Append-Only Trigger integration tests.
2. **Web Vite Production Build:** Verifies React 19 + Vite 8 bundles all 12 lazy-loaded portals cleanly.
3. **Hardhat 3 Solidity `0.8.36` Compile:** Compiles `contracts/TouristIdRegistry.sol` with zero external plugin conflicts.

---

## 2. Live 7-Minute Demo Rehearsal & Tamper Proof (`P16`)
1. Start multi-arch PostGIS `18-3.6` + Hardhat `3.0`:
   ```powershell
   docker compose up -d
   ```
2. Start Spring Boot `4.1.4` backend (`demo` profile enables 15s deviation/signal-loss timers):
   ```powershell
   mvn -f .\backend\pom.xml spring-boot:run "-Dspring-boot.run.profiles=demo"
   ```
3. Start React 19 frontend (`http://localhost:5173`):
   ```powershell
   cd .\web
   npm run dev
   ```
4. Live SQL Tamper Toggle during Step 6 (`/safety/audit` for `SAFAR-2026-0001`):
   ```powershell
   powershell -ExecutionPolicy Bypass -File .\scripts\demo-tamper-toggle.ps1 -Action Tamper
   powershell -ExecutionPolicy Bypass -File .\scripts\demo-tamper-toggle.ps1 -Action Restore
   ```

---

## 3. `P1`–`P16` Proof Coverage Matrix

| Proof | Block | Requirement Verified | Automated Test / Script |
|---|---|---|---|
| **P1** | B1 | Booth Digital ID issuance with random-IV AES-256-GCM, HMAC blind-index dedup, and async `ChainOutboxWorker` (`PENDING -> ANCHORED`) | `CryptoUtilTest`, `BoothControllerTest` |
| **P2** | B2 | Strictly 8 masked Zero-PII fields in `VerifyTouristResponse`; valid `SEED_QR` passes; forged HMAC fails; manual code logs `MANUAL_CODE` | `VerifyTouristResponseZeroPiiTest`, `OperatorVerifyControllerTest` |
| **P3** | B1 | Marking Tourist ID `LOST` / `REVOKED` evicts `UserStatusCache` immediately and blocks subsequent JWT calls (`401`) | `BoothControllerTest`, `TouristSelfAndSecurityTest` |
| **P4** | B2 | Bike QR scan holds escrow (`ESCROW_HELD`); 6-digit OTP verify flips `RELEASED`; 4th wrong OTP locks; domestic Form III returns `400` | `OtpServiceTest`, `Form3ServiceTest`, `EscrowReleaseAndBookingFlowTest` |
| **P5** | B5/B2 | Razorpay Test Mode & Sandbox payment verification binds `(bookingId, touristId, orderId, serverPrice)` + constant-time HMAC-SHA256 | `PaymentBillingServiceImplTest`, `MarketplaceBookingTest` |
| **P6** | B5 | Idempotent payment capture creates `0` duplicate ledger rows; automatic offline `SANDBOX` fallback works with zero network | `PaymentBillingServiceImplTest`, `gateG2RoutesAndMath.test.mjs` |
| **P7** | B5 | Balanced 4-account double-entry ledger (`1000_ESCROW_CASH` debit == `4000_SAFAR_COMMISSION_REV` + `2100_GST` + `2200_TCS` + `2000_OPERATOR` credits) | `PaymentBillingServiceImplTest`, `BlockchainAuditAnomalyAndRevenueTest` |
| **P8** | B2 | `hotel1` QR check-in (`HOTEL_CHECKIN`) releases Homestay/Tour escrow (`ESCROW_HELD -> RELEASED`) and surfaces printable GST invoice | `EscrowReleaseAndBookingFlowTest`, `RevenueDashboardPage.jsx` |
| **P9** | B3 | Android 14–16 (`targetSdk 36`) `LocationTrackingService` (`ServiceCompat` location guard) + Room `OfflinePingQueue` idempotent `client_ping_id` flush | `LocationIngestionServiceTest`, `gateG3AndroidAndProofSuite.test.mjs` |
| **P10** | B3 | GPS jitter (`accuracy_m > 100` or single spike) fires `0` alerts; sustained `>500m` deviation fires `1` STOMP alert | `DeviationTrackerTest`, `TripQueryAndSimulationTest` |
| **P11** | B3/B4 | Entering Mawkdok `risk_zones` polygon fires `RISK_ZONE` alert; silent active trip fires `SIGNAL_LOSS` with driver phone | `TripAndRiskZoneTest`, `SafetyEscrowFreezeAndSignalLossTest` |
| **P12** | B4 | Tourist Distress PIN `9999` returns byte-identical neutral HTTP 200 (`ack-pin`); Officer `verify-pin` returns red Coercion Script + Police dispatch | `DualPinCamouflageTest`, `IncidentDrawer.jsx`, `AlertsFragment.java` |
| **P13** | B4/B2 | `SOS_POLICE`, `SOS_AMBULANCE`, `SILENT_DISTRESS`, or `PIN_LOCKOUT_ALERT` (even with `tripId = null`) freezes active booking (`ON_HOLD_SAFETY`) | `SafetyEscrowFreezeAndSignalLossTest` |
| **P14** | B1/B4 | 3 wrong Dual-PIN attempts lock incident + raise `PIN_LOCKOUT_ALERT`; 11th failed login triggers proxy-safe `429` despite spoofed `X-Forwarded-For` | `DualPinCamouflageTest`, `LoginRateLimitFilterTest` |
| **P15** | B4/B5 | PostgreSQL `BEFORE UPDATE OR DELETE` triggers enforce append-only immutability on both `incident_events` and `ledger_entries` | `IncidentEventsImmutabilityIntegrationTest`, `LedgerImmutabilityIntegrationTest` |
| **P16** | B5 | Seed `SAFAR-2026-0001` (`8c538b3c...`) verifies GREEN (`onChainMatch: true`); direct SQL edit to `full_name` flips `/safety/audit` RED (`tamperDetected: true`) | `BlockchainAuditAnomalyAndRevenueTest`, `demo-tamper-toggle.ps1` |
