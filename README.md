# SAFAR — Smart Tourist Safety Monitoring & Incident Response System

SAFAR (**SIH25002**, Ministry of DoNER) is a unified Spring Boot 4 (Java 25 LTS) + PostgreSQL 18 / PostGIS 3.6 monolith serving three role-isolated clients: the **Tourist Android App**, the **Operator Web Portal**, and the **Safety Command & Booth Portal**.

## Prerequisites

- **Java 25 LTS** (Eclipse Temurin `25.x`)
- **Docker Desktop 27+** (Compose v2) for PostgreSQL 18 + PostGIS 3.6
- **Node.js 26 LTS** (or 24 LTS / 22.10+) for Web (`web/`) and Hardhat 3 (`contracts/`)
- **Android Studio Meerkat+** (SDK 36, AGP 8.9.1+) for Mobile (`android/`)

## 4-Step Quickstart

1. **Configure Environment & Start PostGIS (`:5432`)**
   ```bash
   cp .env.example .env
   docker compose up -d
   ```
   Verify PostGIS is healthy:
   ```bash
   docker exec -it safar-postgres psql -U safar -d safar -c "SELECT PostGIS_Version();"
   ```

2. **Start the Spring Boot Backend (`:8080`)**
   ```bash
   cd backend
   ./mvnw spring-boot:run
   ```
   *(Use `-Dspring-boot.run.profiles=demo` for live-judging timers: 15s deviation, 30s signal-loss.)*
   - Health: `http://localhost:8080/actuator/health`
   - Swagger UI: `http://localhost:8080/swagger-ui.html`

3. **Start the React Web Portal (`:5173`)**
   ```bash
   cd web
   cp .env.example .env
   npm ci
   npm run dev
   ```

4. **Compile Smart Contracts (`contracts/`, Hardhat 3 + Solidity `0.8.36`)**
   ```bash
   cd contracts
   npm ci
   npx hardhat compile
   ```

## Demo Seed Accounts (`R__seed_demo.sql`)

All demo users share password `Safar@123`:

| Username | Role | Sub-Role | Notes |
|---|---|---|---|
| `booth1` | `SAFETY` | `BOOTH` | Tourism booth issuance & revocation |
| `police1` | `SAFETY` | `POLICE` | Live Command Map & incident dispatch |
| `hotel1` | `OPERATOR` | `HOTEL` | Masked QR/manual verification & Form III |
| `cab1` | `OPERATOR` | `CAB` | Cab boarding verification & route tracking |
| `tourist1` | `TOURIST` | `—` | Seeded profile `SAFAR-2026-0001` (`ACTIVE`, expires `2027-12-31`) |

## Running Automated Tests

```bash
cd backend && ./mvnw -B test
cd web && npm run build
```
