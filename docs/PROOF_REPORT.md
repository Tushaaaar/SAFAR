# SAFAR v3.3 — Official Gate G3 Proof Execution Report (`P1`–`P16`)

- **Project:** SAFAR v3.3 (`SIH25002` — Smart Tourist Safety Monitoring, Zero-PII Identity & Verified Escrow Commission Platform)
- **Repository:** `https://github.com/Tushaaaar/SAFAR`
- **Stack Verified:** Spring Boot `4.1.4` (Java `25`), Multi-Arch PostGIS `18-3.6` (`imresamu/postgis:18-3.6-bookworm`), Flyway `V01..V71` + `R__seed_demo.sql` (`rev 3`), Hardhat `3.0` (`Solidity 0.8.36`), React `19` + Vite `8.4` (`12/12` live portals), Android `SDK 36` (`AGP 8.9.1` / `Gradle 8.11.1`, `19` Java classes).
- **Overall Gate Status:** **GATE G1 PASS · GATE G2 PASS · GATE G3 PASS (`16 / 16` Proofs Verified)**

---

## `P1`–`P16` Verification Ledger

| ID | Proof Title | Verification Evidence | Result |
|---|---|---|---|
| **P1** | Booth `<200ms` Issuance, Random-IV AES-GCM & Async Chain Outbox | `CryptoUtilTest` + `BoothControllerTest` verify distinct ciphertext IVs, blind-index `48cb23...`, non-blocking issuance (`never().anchorId` inline), and `ChainOutboxWorker` `PENDING -> ANCHORED`. | **PASS** |
| **P2** | 8-Field Zero-PII Whitelist & HMAC-SHA256 Signed QR | `VerifyTouristResponseZeroPiiTest` + `OperatorVerifyControllerTest` verify exact 8 JSON keys (zero Aadhaar/Passport/phone), `SEED_QR` valid, tampered HMAC rejected, manual code logged `MANUAL_CODE`. | **PASS** |
| **P3** | Instant Revocation & Active JWT Cutoff | `BoothControllerTest` + `TouristSelfAndSecurityTest` verify `LOST`/`REVOKED` evicts `UserStatusCache` and rejects active tourist JWT + STOMP `CONNECT` immediately. | **PASS** |
| **P4** | 6-Digit Bike OTP Escrow Lock & Statutory Form III | `OtpServiceTest`, `Form3ServiceTest`, `EscrowReleaseAndBookingFlowTest` verify Bike QR scan keeps `ESCROW_HELD`, 6-digit OTP releases payout, 4th invalid attempt locks, and domestic Form III returns `400`. | **PASS** |
| **P5** | Server-Priced Razorpay Checkout & Constant-Time HMAC | `MarketplaceBookingTest` + `PaymentBillingServiceImplTest` prove client cannot inject price, `(bookingId, touristId, orderId)` binding holds, and `MessageDigest.isEqual` rejects forged signatures. | **PASS** |
| **P6** | Offline Sandbox Fallback & Replay Idempotency | `PaymentBillingServiceImplTest` + `gateG2RoutesAndMath.test.mjs` verify duplicate `verifyAndCapture` posts `0` duplicate ledger rows and `SANDBOX` checkout captures 100% offline. | **PASS** |
| **P7** | Balanced 4-Account Double-Entry Commission Ledger | `PaymentBillingServiceImplTest` + `BlockchainAuditAnomalyAndRevenueTest` verify `SUM(debit_paise) == SUM(credit_paise)` across `1000_ESCROW_CASH`, `4000_SAFAR_COMMISSION_REV`, `2100_GST_PAYABLE`, `2200_TCS_PAYABLE`, and `2000_OPERATOR_PAYABLE`. | **PASS** |
| **P8** | Homestay QR Check-In Escrow Release & Printable GST Invoice | `EscrowReleaseAndBookingFlowTest` + `RevenueDashboardPage.jsx` verify `HOTEL_CHECKIN` QR transitions settlement `ESCROW_HELD -> RELEASED` and exposes `@media print` GST Tax Invoice. | **PASS** |
| **P9** | Android SDK 36 Screen-Off Foreground GPS & Room Offline Queue | `LocationIngestionServiceTest` + `gateG3AndroidAndProofSuite.test.mjs` verify `ACCESS_FINE_LOCATION` check before `ServiceCompat.startForeground(..., FOREGROUND_SERVICE_TYPE_LOCATION)`, Room SQLite queue, and `0`-duplicate `client_ping_id` batch ingestion. | **PASS** |
| **P10** | GPS Jitter Immunity vs. Sustained `>500m` Corridor Deviation | `DeviationTrackerTest` + `TripQueryAndSimulationTest` verify `accuracy_m > 100` / single spikes fire `0` alerts while sustained `>500m` deviation fires `1` `ROUTE_DEVIATION` STOMP alert. | **PASS** |
| **P11** | PostGIS Risk Zone Geofence & Dead-Zone Signal-Loss Watchdog | `TripAndRiskZoneTest` + `SafetyEscrowFreezeAndSignalLossTest` verify polygon entry triggers `RISK_ZONE` and `SignalLossScheduler` raises `SIGNAL_LOSS` carrying tourist + cab driver phone numbers. | **PASS** |
| **P12** | Two-Surface Dual-PIN Coercion Camouflage | `DualPinCamouflageTest` proves tourist `ack-pin` returns byte-identical HTTP 200 JSON on Safe `1234` vs Distress `9999`, while Officer `verify-pin` returns red `COERCION ALERT` script and dispatches Police silently. | **PASS** |
| **P13** | Automatic Safety Incident Escrow Freeze (`ON_HOLD_SAFETY`) | `SafetyEscrowFreezeAndSignalLossTest` proves `SOS_POLICE` (even with `tripId = null`) and `SILENT_DISTRESS` automatically freeze active operator settlement to `ON_HOLD_SAFETY`. | **PASS** |
| **P14** | Proxy-Safe Login Rate Limiter & 3-Strike PIN Lockout | `LoginRateLimitFilterTest` + `DualPinCamouflageTest` prove 11th login from untrusted `X-Forwarded-For` returns `429` and 3rd wrong PIN locks incident + raises `PIN_LOCKOUT_ALERT`. | **PASS** |
| **P15** | Dual PostgreSQL Append-Only Triggers (`incident_events` & `ledger_entries`) | `IncidentEventsImmutabilityIntegrationTest` + `LedgerImmutabilityIntegrationTest` execute live `UPDATE`/`DELETE` on PostGIS `18-3.6` in CI and assert trigger exception enforcement. | **PASS** |
| **P16** | Cryptographic Seed Integrity & Live SQL Tamper Detection | `BlockchainAuditAnomalyAndRevenueTest` verifies `SAFAR-2026-0001` (`8c538b3c114480d9bebc6849211a2a4e5b82dc00045e3dd195828bb9f91d3169`) matches on-chain GREEN and direct SQL edit to `full_name` flips `tamperDetected: true` RED immediately. | **PASS** |
