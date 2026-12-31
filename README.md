# SAFAR v3.3 — Smart Tourist Safety Monitoring, Zero-PII Identity & Commission Platform

**Problem Statement & Commercial Model:** Smart India Hackathon (`SIH25002`, Ministry of DoNER) + **Trust-Coupled Razorpay Test Mode Commission & Escrow Marketplace**  
**Repository:** https://github.com/Tushaaaar/SAFAR  
**Cost & Portability:** **₹0 Total Cost** — Verified for **Windows x64 + Apple Silicon macOS (`arm64`) + Ubuntu CI** using 100% Free/Open-Source tools + Free Razorpay Test Mode (`success@razorpay`, zero KYC) + Offline Sandbox Fallback.

---

## Quick Start (4 Commands)

```bash
# 1. Start Multi-Arch PostGIS 18-3.6 (:5432) + Hardhat 3 Registry (:8545)
cp .env.example .env
docker compose up -d

# 2. Run Spring Boot 4.1.4 (Java 25 LTS) Monolith (:8080)
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=demo

# 3. Run React 19 + Vite 8 Web Portal (:5173, LAN Hotspot Ready)
cd web && npm install && npm run dev
```

> **Production Deployment (AWS Amplify Free Tier + ₹0 Student Stack):** See [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) and [amplify.yml](amplify.yml).

---

## 5 Full-Stack Railway Blocks

| Member | Block | Branch | Flyway SQL | Backend Packages (`com.safar.*`) | Web Routes | Android Slice |
|---|---|---|---|---|---|---|
| **M1 (Lead)** | B1: Identity, Booth & Security | `block/1-identity` | `V10+` | `auth`, `touristid`, `common`, `config` | `/login`, `/safety/booth` | `LoginActivity`, `DigitalIdFragment` |
| **M2** | B2: Operator, Form III & Marketplace | `block/2-operator` | `V20+`, `V60+` | `operator`, `marketplace` | `/operator/verify`, `/operator/form3/:code`, `/operator/listings`, `/tourist/explore` | `CheckInOtpFragment`, `TouristBookingsFragment` |
| **M3** | B3: Trips, GPS & Geo-Fence | `block/3-tracking` | `V30+` | `trip`, `geofence` | `/operator/trips`, `<RouteLayer/>`, `<RiskZoneLayer/>` | `android/` shell (Gradle `8.11.1`), `TripTrackingFragment`, `LocationTrackingService` |
| **M4** | B4: SOS, Dual-PIN & Live Command | `block/4-incident` | `V40+` | `incident`, `WebSocketConfig` | `/safety/map`, `/safety/incidents` | `SosBottomSheet`, `PinSettingsFragment`, `AlertsFragment` |
| **M5** | B5: Razorpay Billing, Ledger, Chain & QA | `block/5-trust-ai` | `V01`, `V50+`, `V70+`, `R__seed_demo.sql` | `blockchain`, `anomaly`, `billing` | `/safety/audit`, `/safety/revenue`, `/operator/payouts` | `BookingPaymentActivity`, `SafetyTrustCard`, `run-proof-suite.ps1` |

---

## Locked Free/OSS LTS Toolchain

| Layer | Version |
|---|---|
| **Backend** | Java **25 LTS** + Spring Boot **`4.1.4`** + Jackson 3 + Testcontainers 2.0 |
| **Spatial DB** | `imresamu/postgis:18-3.6-bookworm` (`amd64` + `arm64` native, SRID `4326`) |
| **Blockchain** | Hardhat **`3.x`** + Solidity **`0.8.36`** (`0x5FbDB2315678afecb367f032d93F642f64180aa3`) + Sepolia/Amoy EIP-155 Signer |
| **Web Portal** | Node **`>=22.13`** (`24` LTS) + React **`19.1`** + Vite **`8.x`** + `react-leaflet 5` |
| **Android** | AGP **`8.9.1`** + Gradle **`8.11.1`** + `compileSdk` / `targetSdk 36` (`minSdk 26`, Java 17) |
| **Payments** | Razorpay Test Mode (`razorpay-java:1.4.10`, `checkout.js`, `checkout:1.6.41`) + Sandbox Fallback |

## Seeded Demo Accounts (Password: `Safar@123`)
- **Safety & Revenue Command:** `booth1` (`SAFETY/BOOTH`), `police1` (`SAFETY/POLICE`)
- **Verified Partner Operators:** `hotel1` (`OPERATOR/HOTEL`), `cab1` (`OPERATOR/CAB`), `bike1` (`OPERATOR/BIKE`)
- **Tourist:** `tourist1` (`TOURIST`, Digital ID `SAFAR-2026-0001`, Safe PIN `1234`, Silent-Distress PIN `9999`)
