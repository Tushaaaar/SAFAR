# SAFAR v3.3 Production Readiness Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Take SAFAR from a demo/hackathon stack to a zero-shortcut, horizontally scalable, production-grade deployment: no forgeable payments, reconciled Razorpay `payment.captured` webhooks, `HttpOnly` cookie sessions with server-side logout revocation, Android Keystore-encrypted tokens, no PII leaks over WebSocket, multi-replica cluster safety (`pg_try_advisory_xact_lock` + `LISTEN/NOTIFY` + DB rate limiting), real EIP-155 signed EVM raw transactions (public/permissioned chain or persistent Anvil), reproducible container images, HTTPS/CSP, full DB + chain + KYC photo backups, and a one-command rolling deploy.

**Architecture:** One or more Linux backend replicas behind **Caddy 2** (auto-HTTPS + `/actuator/health/readiness` active load-balancing; serves the React build and reverse-proxies `/api`, `/ws`, `/ws-sockjs`, `/actuator/health` same-origin), **Spring Boot 4.1.4** (`prod,chain` profiles, stateless & multi-replica safe via PostgreSQL 18 advisory locks, `LISTEN/NOTIFY`, and `revoked_tokens` / `login_rate_limits`), **PostGIS 18-3.6** (private internal network), and either a **public/permissioned EVM RPC** (`eth_sendRawTransaction` via BouncyCastle secp256k1) or **Foundry Anvil** (persistent private EVM ledger). GitHub Actions builds images, pushes to GHCR, and performs zero-downtime deploys over SSH.

**Tech Stack:** Spring Boot 4.1.4 / Java 25, React 19 + Vite 8, PostgreSQL 18 + PostGIS 3.6, BouncyCastle 1.80 (secp256k1 EIP-155 RLP), Caddy 2, Foundry Anvil / Public EVM RPC, Docker Compose, GitHub Actions + GHCR, Android AGP 8.9.1 / Gradle 8.11.1 / Android Keystore AES-256-GCM.

**Spec:** This document, section **"Audit Findings"** below. Project rules: `AGENTS.md`, `PRD.md`.

## Global Constraints

- Spring Boot 4 rules from `AGENTS.md` §2 apply verbatim: `@MockitoBean` (never `@MockBean`), `org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc`, Jackson 3 `tools.jackson.*` (`JsonNode#asString`, never deprecated `asText`), `spring-boot-starter-flyway`, zero `org.web3j:core`.
- Never edit a merged `V*` migration. New schema additions for production auth revocation & cluster rate limiting live in `V11__auth_revocation_and_ratelimit.sql` (Block 1 `V10+` range, zero cross-block FKs).
- Never rewrite/force-push history. Never `git add .` / `git add -A`; stage explicit paths.
- Money stays `BIGINT` paise. JTS `Point(lng, lat)` SRID 4326.
- Postgres image: `imresamu/postgis:18-3.6-bookworm`, `PGDATA=/var/lib/postgresql/18/docker`, volume `/var/lib/postgresql`.
- Multi-replica safe (`--scale backend=2+`): zero unbounded `ConcurrentHashMap` growth, zero uncoordinated `@Scheduled` loops, zero single-node-only STOMP broadcasts.
- Every new secret ≥ 32 bytes, generated with `openssl rand -base64 48`.
- Block ownership (`AGENTS.md` §1): each task lists its owning block for the commit/merge. Tushar (M1, lead) merges everything to `main`.

---

## Audit Findings

Severity: **P0** = must fix before any public deploy, **P1** = fix before real users, **P2** = hardening.

### Must REMOVE / disable in production

| # | Sev | Finding | Evidence | Fix (Task) |
|---|---|---|---|---|
| R1 | P0 | **Forgeable payments.** `SandboxPaymentGateway.verifySignature` accepts the public token `sandbox_sig_<orderId>_<paymentId>`; `RazorpayPaymentGateway` silently falls back to sandbox when keys are missing **or Razorpay errors**. Anyone can mark a booking paid. | `billing/SandboxPaymentGateway.java:44-48`, `RazorpayPaymentGateway.java:43-62` | Task 2 |
| R2 | P0 | **Demo accounts with known password in prod.** `R__seed_demo.sql` runs in every profile and creates `booth1`…`bike1` with `Safar@123` plus a fake tourist. | `db/migration/R__seed_demo.sql:7-15` | Task 4 |
| R3 | P0 | **Demo credentials shown on login page** (`Safar@123` prefilled, one-click persona cards). | `web/src/pages/LoginPage.jsx:60-61,203,236` | Task 10 |
| R4 | P0 | **Dev crypto defaults** baked into `@Value` / `application.yml` (`safar-dev-only-*`). Guard covers only 4 of them; webhook secret, Razorpay keys, DB password, CORS are unchecked. | `application.yml:60-70`, `SecurityConfig.java:64-73` | Task 4 |
| R5 | P1 | Dev CORS defaults: `http://192.168.*.*:5173`, `https://*.trycloudflare.com`. | `application.yml:56` | Task 4 |
| R6 | P1 | Swagger UI / OpenAPI enabled (only auth-gated in prod, still served). | Boot log warning | Task 4 |
| R7 | P1 | Android: cleartext HTTP allowed globally; default backend `http://10.0.2.2:8080/`; user-editable server URL in release builds. | `res/xml/network_security_config.xml`, `SessionManager.java:19` | Task 11 |
| R8 | P1 | Demo-only UI buttons (Test STOMP SOS, Simulate Drive, Load Seed QR) call `!prod` endpoints. | `LiveCommandMapPage.jsx:91`, `CabTripsPage.jsx:350`, `VerifyTouristPage.jsx:44,226` | Task 10 |
| R9 | P2 | Untracked junk in repo root: `M1_Tushar_Day2/`, `M1_Tushar_Day2.zip`. | `git status` | Task 1 |
| R10 | P2 | Public OSM tile server used directly (violates OSM Tile Usage Policy at production volume). | `CabTripsPage.jsx:294`, `LiveCommandMapPage.jsx:125` | Task 5 |
| R11 | P0 | **Android hardcoded seed identity & demo checkout button in release APKs.** `SessionManager` defaults to `Emily Watson` / `SAFAR-2026-0001` + seed QR token; `LoginActivity` prefills `tourist1` / `Safar@123`; `BookingPaymentActivity` & Web `PaymentCheckoutModal` show offline Sandbox payment controls/test labels outside demo mode. | `SessionManager.java:75-92`, `LoginActivity.java:58-64`, `BookingPaymentActivity.java:92-95`, `PaymentCheckoutModal.jsx:120` | Tasks 10, 11 |
| R12 | P2 | **Deprecated Jackson 3 `JsonNode#asText()` calls** trigger compiler deprecation warnings in `RazorpayWebhookService` & `EvmRpcBlockchainIdService`. | `RazorpayWebhookService.java:44-50`, `EvmRpcBlockchainIdService.java:137-142` | Tasks 13, 16 |

### Must ADD / fix

| # | Sev | Finding | Evidence | Fix (Task) |
|---|---|---|---|---|
| A1 | P0 | **PII leak over WebSocket.** STOMP authenticates `CONNECT` but never authorizes `SUBSCRIBE`; any logged-in tourist/operator can subscribe to `/topic/safety/alerts` (names, codes, coordinates, driver phones). | `auth/StompJwtChannelInterceptor.java:31` | Task 3 |
| A2 | P0 | **Broken chain config.** Contract `0x5FbDB…64180aa` and deployer `0xf39F…fFb9226` are 39 hex chars (must be 40: `…64180aa3`, `…fFb92266`). Proven by `safar-hardhat` log `invalid value … ADDRESS`. Hardhat node also loses all state on restart. `.env.example` uses `BLOCKCHAIN_SENDER_ADDRESS` but YAML reads `BLOCKCHAIN_DEPLOYER_ADDRESS`. | `deploy.js:4-5`, `application-chain.yml:4-5`, `EvmRpcBlockchainIdService.java:33-34`, `.env.example:40-41` | Task 8 |
| A3 | P0 | No container images, no prod compose, no TLS, no reverse proxy. | no `Dockerfile` in repo | Tasks 6, 7 |
| A4 | P1 | Web hardcodes `:8080` for API and WS → cannot sit behind HTTPS on 443. | `axiosClient.js:12`, `wsClient.js:12` | Task 5 |
| A5 | P1 | No security headers (CSP, HSTS, nosniff, Permissions-Policy). | — | Task 6 |
| A6 | P1 | No `prod` Spring profile: no forwarded-header handling, graceful shutdown, health probes, structured logs, Flyway clean protection. | `application.yml` | Task 4 |
| A7 | P1 | Lockfiles untracked; CI uses `npm install` (non-reproducible builds, no audit). | `git status`, `ci.yml:70-74,96` | Tasks 1, 9 |
| A8 | P1 | No way to create real staff/operator accounts (only seed). | no admin endpoint | Task 12 |
| A9 | P1 | No backups/restore (including `/data/uploads` KYC photos!), no runbook, no smoke test, no rollback. | — | Task 12 |
| A10 | P1 | No CD: images not built/published; no Dependabot. | `ci.yml` | Task 9 |
| A11 | P1 | Android has no release signing config, no prod base URL, and stores JWT + QR tokens in plaintext `SharedPreferences` instead of Android Keystore AES-256-GCM. | `android/app/build.gradle`, `SessionManager.java:24` | Task 11 |
| A12 | P0 | **Missing `payment.captured` webhook reconciliation.** `RazorpayWebhookService` handles `payment.failed` & `refund.processed` but ignores `payment.captured` — if a tourist pays via UPI and drops 4G/closes the tab before JS callback returns, money is captured while the booking stays `PENDING_PAYMENT` with zero ledger/escrow entries. | `billing/RazorpayWebhookService.java:51-67` | Task 13 |
| A13 | P0 | **Web JWT exposed in `localStorage` + no server-side logout revocation + no catch-all `500` error sanitizer.** XSS could read `localStorage` JWT; logged-out tokens remain valid for 8h; unhandled runtime/SQL exceptions bypass `GlobalExceptionHandler`. | `axiosClient.js:27`, `AuthController.java`, `GlobalExceptionHandler.java` | Task 14 |
| A14 | P1 | **Single-node scaling & OOM bottlenecks.** Unbounded `ConcurrentHashMap` in `LoginRateLimitFilter` & `UserStatusCache`; duplicate `@Scheduled` execution across replicas in `SignalLossScheduler` & `ChainOutboxWorker`; single-JVM STOMP broadcasts in `IncidentBroadcaster`. | `LoginRateLimitFilter.java:29`, `SignalLossScheduler.java:29`, `ChainOutboxWorker.java:34`, `IncidentBroadcaster.java:18` | Task 15 |
| A15 | P1 | **Unlocked-node-only `eth_sendTransaction`.** Fails on real public/permissioned EVM RPCs (Polygon, Sepolia, Base, Hyperledger Besu) which require locally signed EIP-155 raw transactions (`eth_sendRawTransaction`). | `blockchain/EvmRpcBlockchainIdService.java:96-104` | Task 16 |

### External Owner Inputs (Provided Out-of-Band at Go-Live — Zero Code Shortcuts Remaining)

- **DNS & Linux Host:** Public domain `A` record pointing to the deployment VM (`DEPLOY_HOST`, `DEPLOY_USER`, `DEPLOY_SSH_KEY`).
- **Razorpay Credentials:** `rzp_live_*` (post-KYC) or `rzp_test_*` (pilot) API key pair + `RAZORPAY_WEBHOOK_SECRET`.
- **EVM Network Choice:** Either internal persistent Anvil (zero external RPC needed) or external RPC URL + `BLOCKCHAIN_SIGNER_PRIVATE_KEY` + deployed `BLOCKCHAIN_CONTRACT_ADDRESS`.
- **Android Release Keystore:** `.jks` signing file + `android/keystore.properties` (never committed).

---

## File Structure

| File | Action | Responsibility | Block |
|---|---|---|---|
| `.gitignore` | Modify | ignore member bundles/zips | B1 |
| `web/package-lock.json`, `contracts/package-lock.json` | Add | reproducible installs | B2 / B5 |
| `backend/.../billing/RazorpayPaymentGateway.java` | Modify | no sandbox fallback when disallowed | B5 |
| `backend/.../billing/RazorpayPaymentGatewayProdModeTest.java` | Create | proves R1 fixed | B5 |
| `backend/.../billing/PaymentBillingServiceImplTest.java` | Modify | new ctor arg | B5 |
| `backend/.../auth/StompJwtChannelInterceptor.java` | Modify | authorize SUBSCRIBE | B1 |
| `backend/.../auth/StompJwtChannelInterceptorTest.java` | Create | proves A1 fixed | B1 |
| `backend/src/main/resources/application-prod.yml` | Create | prod profile | B1 |
| `backend/src/main/resources/application.yml` | Modify | Flyway seed location for non-prod | B1 |
| `backend/src/main/resources/db/seed/R__seed_demo.sql` | Move (from `db/migration/`) | demo-only seed | B5 |
| `backend/.../config/ProductionConfigGuard.java` | Create | fail-fast prod config checks | B1 |
| `backend/.../config/ProductionConfigGuardTest.java` | Create | guard tests | B1 |
| `backend/.../config/SecurityConfig.java` | Modify | remove old guard (moved) | B1 |
| `backend/.../config/ProdProfileResourcesTest.java` | Create | asserts prod YAML + chain addresses | B1 |
| `web/src/api/axiosClient.js`, `web/src/api/wsClient.js` | Modify | same-origin URLs | B2 / B4 |
| `web/vite.config.js` | Modify | dev proxy to :8080 | B2 |
| `web/src/utils/mapTiles.js` | Create | configurable tile server | B3 |
| `web/src/utils/appMode.js` | Create | `DEMO_MODE` flag | B2 |
| `web/src/pages/**` (4 files) | Modify | gate demo UI | B1-B4 |
| `web/tests/productionReadiness.test.mjs` | Create | web prod assertions | B2 |
| `backend/Dockerfile`, `backend/.dockerignore` | Create | backend image | B1 |
| `web/Dockerfile`, `web/.dockerignore`, `web/Caddyfile` | Create | web+proxy image | B2 |
| `docker-compose.prod.yml`, `.env.prod.example` | Create | prod stack | B1 |
| `contracts/scripts/deploy.js`, `application-chain.yml`, `EvmRpcBlockchainIdService.java`, `.env.example`, `README.md` | Modify | fix addresses | B5 |
| `.github/workflows/ci.yml` | Modify | `npm ci`, audit, image build | B1 |
| `.github/workflows/release.yml`, `.github/workflows/deploy.yml`, `.github/dependabot.yml` | Create | publish + deploy | B1 |
| `android/app/build.gradle`, `android/app/src/{main,debug}/res/xml/network_security_config.xml`, `SessionManager.java`, `LoginActivity.java`, `BookingPaymentActivity.java` | Modify/Create | release hardening + Android Keystore AES-GCM + strip demo defaults | B3 / B1 / B5 |
| `scripts/backup-db.sh`, `scripts/restore-db.sh`, `scripts/create-staff-user.sql`, `scripts/smoke-prod.sh`, `docs/DEPLOYMENT.md` | Create | operations (DB + Anvil + `/data/uploads` photo backups) | B1 |
| `backend/.../marketplace/BookingQueryService.java`, `BookingQueryServiceImpl.java` | Modify | `markBookingConfirmedIfPending` for webhook capture | B2 |
| `backend/.../billing/RazorpayWebhookService.java`, `RazorpayWebhookServiceTest.java` | Modify/Create | `payment.captured` idempotent ledger/escrow reconciliation + Jackson 3 `asString` | B5 |
| `backend/src/main/resources/db/migration/V11__auth_revocation_and_ratelimit.sql` | Create | `revoked_tokens` & `login_rate_limits` tables | B1 |
| `backend/.../auth/{AuthController,JwtAuthFilter,StompJwtChannelInterceptor,RevokedTokenService}.java`, `common/GlobalExceptionHandler.java` | Modify/Create | `HttpOnly` cookie session, `POST /api/auth/logout` revocation, CSRF header check, `500` sanitizer | B1 |
| `backend/.../common/PostgresClusterLocks.java`, `auth/{LoginRateLimitFilter,UserStatusCache}.java`, `incident/{SignalLossScheduler,IncidentBroadcaster}.java`, `touristid/ChainOutboxWorker.java` | Modify/Create | multi-replica advisory locks, DB rate limit, bounded caches, `LISTEN/NOTIFY` STOMP fan-out | B1 / B3 / B4 |
| `backend/.../blockchain/{EvmRawTransactionSigner,EvmRpcBlockchainIdService,EvmRawTransactionSignerTest}.java` | Modify/Create | BouncyCastle secp256k1 EIP-155 `eth_sendRawTransaction` signing | B5 |

---

### Task 1: Repository hygiene and lockfiles (B1 lead + B2/B5)

**Files:**
- Modify: `.gitignore`
- Add: `web/package-lock.json`, `contracts/package-lock.json`
- Delete (untracked, local only): `M1_Tushar_Day2/`, `M1_Tushar_Day2.zip`

**Interfaces:** Produces committed lockfiles that Task 9 (`npm ci`) and Task 6 (Docker build) rely on.

- [ ] **Step 1: Append ignore rules to `.gitignore`**

```gitignore

# Member hand-off bundles (shared out-of-band, never committed)
M[0-9]_*_Day*/
*.zip
```

- [ ] **Step 2: Delete the local bundles**

Run (PowerShell): `Remove-Item -Recurse -Force d:\SAFAR\M1_Tushar_Day2, d:\SAFAR\M1_Tushar_Day2.zip`

- [ ] **Step 3: Regenerate lockfiles deterministically**

Run: `cd web; npm install --no-audit --no-fund; cd ..\contracts; npm install --no-audit --no-fund`
Expected: `web/package-lock.json` and `contracts/package-lock.json` exist; `cd web; npm ci; npm run build` succeeds.

- [ ] **Step 4: Verify tree**

Run: `git status --short`
Expected: only `.gitignore`, `web/package-lock.json`, `contracts/package-lock.json`.

- [ ] **Step 5: Commit**

```bash
git add .gitignore web/package-lock.json contracts/package-lock.json
git commit -m "chore: commit npm lockfiles and ignore member hand-off bundles"
```

---

### Task 2: Close the forgeable-payment hole (B5) — fixes R1

**Files:**
- Modify: `backend/src/main/java/com/safar/billing/RazorpayPaymentGateway.java`
- Modify: `backend/src/test/java/com/safar/billing/PaymentBillingServiceImplTest.java:76`
- Create: `backend/src/test/java/com/safar/billing/RazorpayPaymentGatewayProdModeTest.java`

**Interfaces:**
- Produces: new property `safar.payment.sandbox-allowed` (boolean, default `true`); Task 4 sets it `false` in `application-prod.yml`.
- New constructor: `RazorpayPaymentGateway(String configuredMode, String razorpayKeyId, String razorpayKeySecret, SandboxPaymentGateway sandboxGateway, boolean sandboxAllowed)`.

- [ ] **Step 1: Write the failing test**

```java
package com.safar.billing;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RazorpayPaymentGatewayProdModeTest {

    private final SandboxPaymentGateway sandbox =
            new SandboxPaymentGateway("unit-test-webhook-secret-at-least-32-bytes");

    @Test
    void createOrderRefusesSandboxFallbackWhenSandboxDisallowed() {
        RazorpayPaymentGateway gateway = new RazorpayPaymentGateway("razorpay", "", "", sandbox, false);

        assertThatThrownBy(() -> gateway.createOrder(UUID.randomUUID(), 10_000L, "BK-1"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(503));
    }

    @Test
    void forgedSandboxTokenIsRejectedWhenSandboxDisallowed() {
        RazorpayPaymentGateway gateway = new RazorpayPaymentGateway("razorpay", "", "", sandbox, false);

        assertThat(gateway.verifySignature(
                "SANDBOX", "order_sandbox_x", "pay_x", "sandbox_sig_order_sandbox_x_pay_x")).isFalse();
    }

    @Test
    void sandboxStillWorksWhenAllowedForDemoProfiles() {
        RazorpayPaymentGateway gateway = new RazorpayPaymentGateway("razorpay", "", "", sandbox, true);

        assertThat(gateway.createOrder(UUID.randomUUID(), 10_000L, "BK-1").gatewayMode()).isEqualTo("SANDBOX");
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd backend; .\mvnw.cmd -o test -Dtest=RazorpayPaymentGatewayProdModeTest`
Expected: COMPILATION ERROR — constructor with 5 arguments not found.

- [ ] **Step 3: Implement**

In `RazorpayPaymentGateway.java` add imports and field, extend constructor, and replace `createOrder` / `verifySignature`:

```java
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
```

```java
    private final boolean sandboxAllowed;

    public RazorpayPaymentGateway(
            @Value("${safar.payment.mode:razorpay}") String configuredMode,
            @Value("${safar.payment.razorpay-key-id:}") String razorpayKeyId,
            @Value("${safar.payment.razorpay-key-secret:}") String razorpayKeySecret,
            SandboxPaymentGateway sandboxGateway,
            @Value("${safar.payment.sandbox-allowed:true}") boolean sandboxAllowed
    ) {
        this.configuredMode = configuredMode != null ? configuredMode.trim() : "razorpay";
        this.razorpayKeyId = razorpayKeyId != null ? razorpayKeyId.trim() : "";
        String secret = razorpayKeySecret != null ? razorpayKeySecret.trim() : "";
        this.razorpaySecretBytes = secret.getBytes(StandardCharsets.UTF_8);
        this.liveRazorpayConfigured = "razorpay".equalsIgnoreCase(this.configuredMode)
                && this.razorpayKeyId.startsWith("rzp_")
                && !secret.isEmpty();
        this.sandboxGateway = sandboxGateway;
        this.sandboxAllowed = sandboxAllowed;
    }

    public PaymentOrderView createOrder(UUID bookingId, long amountPaise, String bookingCode) {
        if (!liveRazorpayConfigured) {
            requireSandboxAllowed("Razorpay keys are not configured");
            return sandboxGateway.createOrder(bookingId, amountPaise);
        }
        try {
            RazorpayClient client = new RazorpayClient(
                    razorpayKeyId,
                    new String(razorpaySecretBytes, StandardCharsets.UTF_8)
            );
            JSONObject orderReq = new JSONObject();
            orderReq.put("amount", amountPaise);
            orderReq.put("currency", "INR");
            orderReq.put("receipt", bookingCode != null ? bookingCode : bookingId.toString());
            orderReq.put("payment_capture", 1);

            Order order = client.orders.create(orderReq);
            String gatewayOrderId = order.get("id");
            return new PaymentOrderView("RAZORPAY", razorpayKeyId, gatewayOrderId, amountPaise, "INR");
        } catch (RazorpayException ex) {
            if (!sandboxAllowed) {
                log.error("Razorpay order creation failed: {}", ex.getMessage());
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Payment gateway temporarily unavailable");
            }
            log.warn("Razorpay API unreachable ({}), automatically falling back to offline SANDBOX gateway", ex.getMessage());
            return sandboxGateway.createOrder(bookingId, amountPaise);
        }
    }

    public boolean verifySignature(String gatewayMode, String orderId, String paymentId, String signature) {
        if ("SANDBOX".equalsIgnoreCase(gatewayMode)) {
            return sandboxAllowed && sandboxGateway.verifySignature(orderId, paymentId, signature);
        }
        if (orderId == null || paymentId == null || signature == null || signature.isBlank() || razorpaySecretBytes.length == 0) {
            return false;
        }
        String expectedHex = SandboxPaymentGateway.computeHmacHex(razorpaySecretBytes, orderId + "|" + paymentId);
        return SandboxPaymentGateway.constantTimeEquals(expectedHex, signature.trim().toLowerCase());
    }

    private void requireSandboxAllowed(String reason) {
        if (!sandboxAllowed) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Payment gateway misconfigured: " + reason);
        }
    }
```

In `PaymentBillingServiceImplTest.java:76` change to:

```java
        RazorpayPaymentGateway gateway = new RazorpayPaymentGateway("sandbox", "", "", sandboxGateway, true);
```

- [ ] **Step 4: Run tests**

Run: `cd backend; .\mvnw.cmd -o test -Dtest="RazorpayPaymentGatewayProdModeTest,PaymentBillingServiceImplTest"`
Expected: all PASS.

- [ ] **Step 5: Commit (on `block/5-trust-ai`)**

```bash
git add backend/src/main/java/com/safar/billing/RazorpayPaymentGateway.java backend/src/test/java/com/safar/billing/RazorpayPaymentGatewayProdModeTest.java backend/src/test/java/com/safar/billing/PaymentBillingServiceImplTest.java
git commit -m "fix(block5): refuse sandbox payment fallback and forged sandbox signatures when sandbox is disallowed"
```

---

### Task 3: Authorize STOMP subscriptions (B1) — fixes A1

**Files:**
- Modify: `backend/src/main/java/com/safar/auth/StompJwtChannelInterceptor.java`
- Create: `backend/src/test/java/com/safar/auth/StompJwtChannelInterceptorTest.java`

**Interfaces:** Rule: `SUBSCRIBE` to any destination starting `/topic/safety/` requires authority `SUBROLE_POLICE`. Unauthenticated `SUBSCRIBE` is rejected.

- [ ] **Step 1: Write the failing test**

```java
package com.safar.auth;

import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class StompJwtChannelInterceptorTest {

    private final StompJwtChannelInterceptor interceptor =
            new StompJwtChannelInterceptor(mock(JwtService.class), mock(UserStatusCache.class));

    private static Message<byte[]> subscribe(String destination, String... authorities) {
        StompHeaderAccessor acc = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        acc.setDestination(destination);
        if (authorities.length > 0) {
            acc.setUser(new UsernamePasswordAuthenticationToken("u", null,
                    java.util.Arrays.stream(authorities).map(SimpleGrantedAuthority::new).toList()));
        }
        acc.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], acc.getMessageHeaders());
    }

    @Test
    void policeMaySubscribeToSafetyAlerts() {
        assertThatCode(() -> interceptor.preSend(subscribe("/topic/safety/alerts", "ROLE_SAFETY", "SUBROLE_POLICE"), null))
                .doesNotThrowAnyException();
    }

    @Test
    void touristCannotSubscribeToSafetyAlerts() {
        assertThatThrownBy(() -> interceptor.preSend(subscribe("/topic/safety/alerts", "ROLE_TOURIST"), null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void boothOfficerCannotSubscribeToSafetyAlerts() {
        assertThatThrownBy(() -> interceptor.preSend(subscribe("/topic/safety/alerts", "ROLE_SAFETY", "SUBROLE_BOOTH"), null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void anonymousSubscribeIsRejected() {
        assertThatThrownBy(() -> interceptor.preSend(subscribe("/topic/safety/alerts"), null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd backend; .\mvnw.cmd -o test -Dtest=StompJwtChannelInterceptorTest`
Expected: `touristCannotSubscribeToSafetyAlerts`, `boothOfficerCannot…`, `anonymousSubscribeIsRejected` FAIL (no exception thrown).

- [ ] **Step 3: Implement** — in `preSend`, before `return message;`, add:

```java
        if (accessor != null && StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            String destination = accessor.getDestination();
            if (destination != null && destination.startsWith("/topic/safety/")) {
                boolean isPolice = accessor.getUser() instanceof UsernamePasswordAuthenticationToken auth
                        && auth.getAuthorities().stream().anyMatch(a -> "SUBROLE_POLICE".equals(a.getAuthority()));
                if (!isPolice) {
                    throw new IllegalArgumentException("Subscription to " + destination + " requires Police sub-role");
                }
            }
        }
```

- [ ] **Step 4: Run tests**

Run: `cd backend; .\mvnw.cmd -o test -Dtest=StompJwtChannelInterceptorTest`
Expected: 4/4 PASS.

- [ ] **Step 5: Commit (on `block/1-identity`)**

```bash
git add backend/src/main/java/com/safar/auth/StompJwtChannelInterceptor.java backend/src/test/java/com/safar/auth/StompJwtChannelInterceptorTest.java
git commit -m "fix(block1): restrict /topic/safety STOMP subscriptions to Police sub-role"
```

---

### Task 4: `prod` profile, fail-fast config guard, demo seed isolation (B1 + B5 seed move) — fixes R2, R4, R5, R6, A6

**Files:**
- Create: `backend/src/main/resources/application-prod.yml`
- Modify: `backend/src/main/resources/application.yml` (flyway `locations`)
- Move: `backend/src/main/resources/db/migration/R__seed_demo.sql` → `backend/src/main/resources/db/seed/R__seed_demo.sql`
- Create: `backend/src/main/java/com/safar/config/ProductionConfigGuard.java`
- Modify: `backend/src/main/java/com/safar/config/SecurityConfig.java` (delete `failFastIfDefaultSecretsInProd` and its now-unused fields/params `jwtSecret`, `aesKey`, `blindSecret`, `qrSecret`, `PostConstruct` import)
- Create: `backend/src/test/java/com/safar/config/ProductionConfigGuardTest.java`
- Create: `backend/src/test/java/com/safar/config/ProdProfileResourcesTest.java`

**Interfaces:**
- Consumes: `safar.payment.sandbox-allowed` (Task 2).
- Produces: env vars required in prod (consumed by Task 7 `.env.prod.example`): `DB_URL, DB_USER, DB_PASSWORD, JWT_SECRET, DOC_AES_KEY, DOC_BLIND_INDEX_SECRET, QR_HMAC_SECRET, RAZORPAY_KEY_ID, RAZORPAY_KEY_SECRET, RAZORPAY_WEBHOOK_SECRET, SAFAR_CORS_ORIGIN_PATTERNS, SAFAR_UPLOADS_DIR`.

- [ ] **Step 1: Write the failing tests**

`ProductionConfigGuardTest.java`:

```java
package com.safar.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductionConfigGuardTest {

    private static MockEnvironment validProdEnv() {
        return new MockEnvironment()
                .withProperty("safar.jwt.secret", "x".repeat(48))
                .withProperty("safar.crypto.aes-key", "a".repeat(32))
                .withProperty("safar.crypto.blind-index-secret", "b".repeat(48))
                .withProperty("safar.crypto.qr-hmac-secret", "c".repeat(48))
                .withProperty("safar.payment.razorpay-webhook-secret", "d".repeat(48))
                .withProperty("safar.payment.razorpay-key-id", "rzp_test_abc")
                .withProperty("safar.payment.razorpay-key-secret", "secret")
                .withProperty("safar.payment.sandbox-allowed", "false")
                .withProperty("spring.datasource.password", "e".repeat(32))
                .withProperty("safar.cors.allowed-origin-patterns", "https://safar.example.in");
    }

    @Test
    void acceptsValidProductionConfig() {
        assertThatCode(() -> new ProductionConfigGuard(validProdEnv()).verify()).doesNotThrowAnyException();
    }

    @Test
    void rejectsDevOnlySecret() {
        MockEnvironment env = validProdEnv().withProperty("safar.jwt.secret", "safar-dev-only-jwt-secret-replace-in-prod-32bytes");
        assertThatThrownBy(() -> new ProductionConfigGuard(env).verify()).hasMessageContaining("safar.jwt.secret");
    }

    @Test
    void rejectsShortSecret() {
        MockEnvironment env = validProdEnv().withProperty("safar.crypto.qr-hmac-secret", "short");
        assertThatThrownBy(() -> new ProductionConfigGuard(env).verify()).hasMessageContaining("safar.crypto.qr-hmac-secret");
    }

    @Test
    void rejectsWildcardCors() {
        MockEnvironment env = validProdEnv().withProperty("safar.cors.allowed-origin-patterns", "https://*.trycloudflare.com");
        assertThatThrownBy(() -> new ProductionConfigGuard(env).verify()).hasMessageContaining("CORS");
    }

    @Test
    void rejectsSandboxPaymentsAndDemoDbPassword() {
        assertThatThrownBy(() -> new ProductionConfigGuard(validProdEnv().withProperty("safar.payment.sandbox-allowed", "true")).verify())
                .hasMessageContaining("sandbox");
        assertThatThrownBy(() -> new ProductionConfigGuard(validProdEnv().withProperty("spring.datasource.password", "safar123")).verify())
                .hasMessageContaining("datasource");
    }
}
```

`ProdProfileResourcesTest.java`:

```java
package com.safar.config;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class ProdProfileResourcesTest {

    private static String resource(String name) throws IOException {
        try (InputStream in = ProdProfileResourcesTest.class.getResourceAsStream("/" + name)) {
            assertThat(in).as(name + " exists on classpath").isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void prodProfileExcludesDemoSeedAndSwagger() throws IOException {
        String prod = resource("application-prod.yml");
        assertThat(prod).contains("locations: classpath:db/migration").doesNotContain("db/seed");
        assertThat(prod).contains("sandbox-allowed: false");
        assertThat(prod).doesNotContain("safar-dev-only");
        assertThat(resource("application.yml")).contains("classpath:db/migration,classpath:db/seed");
        assertThat(ProdProfileResourcesTest.class.getResource("/db/migration/R__seed_demo.sql")).isNull();
        assertThat(ProdProfileResourcesTest.class.getResource("/db/seed/R__seed_demo.sql")).isNotNull();
    }

    @Test
    void chainProfileAddressesAreFull20ByteHex() throws IOException {
        String chain = resource("application-chain.yml");
        var m = Pattern.compile("0x[0-9a-fA-F]+").matcher(chain);
        int count = 0;
        while (m.find()) {
            assertThat(m.group()).as("EVM address length").hasSize(42);
            count++;
        }
        assertThat(count).isEqualTo(2);
    }
}
```

(The second test is fixed by Task 8; it is written here so all resource assertions live together. Run it after Task 8.)

- [ ] **Step 2: Run to verify failure**

Run: `cd backend; .\mvnw.cmd -o test -Dtest="ProductionConfigGuardTest,ProdProfileResourcesTest#prodProfileExcludesDemoSeedAndSwagger"`
Expected: compile error (`ProductionConfigGuard` missing) / resource assertions fail.

- [ ] **Step 3: Implement `ProductionConfigGuard.java`**

```java
package com.safar.config;

import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Refuses to start the {@code prod} profile with demo secrets, sandbox payments, or wildcard CORS. */
@Component
@Profile("prod")
public class ProductionConfigGuard {

    private static final List<String> SECRET_KEYS = List.of(
            "safar.jwt.secret",
            "safar.crypto.aes-key",
            "safar.crypto.blind-index-secret",
            "safar.crypto.qr-hmac-secret",
            "safar.payment.razorpay-webhook-secret"
    );

    private final Environment env;

    public ProductionConfigGuard(Environment env) {
        this.env = env;
    }

    @PostConstruct
    public void verify() {
        List<String> problems = new ArrayList<>();
        for (String key : SECRET_KEYS) {
            String value = env.getProperty(key, "");
            if (value.contains("safar-dev-only")) problems.add(key + " uses a safar-dev-only default");
            if (value.getBytes(StandardCharsets.UTF_8).length < 32) problems.add(key + " must be >= 32 bytes");
        }
        if (env.getProperty("safar.payment.sandbox-allowed", Boolean.class, true)) {
            problems.add("safar.payment.sandbox-allowed must be false in prod (sandbox payments are forgeable)");
        }
        if (!env.getProperty("safar.payment.razorpay-key-id", "").startsWith("rzp_")
                || env.getProperty("safar.payment.razorpay-key-secret", "").isBlank()) {
            problems.add("Razorpay key id/secret must be configured in prod");
        }
        String dbPassword = env.getProperty("spring.datasource.password", "");
        if (dbPassword.equals("safar123") || dbPassword.length() < 16) {
            problems.add("spring.datasource.password must be a strong non-demo password");
        }
        String cors = env.getProperty("safar.cors.allowed-origin-patterns", "");
        if (cors.isBlank() || cors.contains("*") || cors.contains("http://")) {
            problems.add("CORS origins must be explicit https origins without wildcards: " + cors);
        }
        if (!problems.isEmpty()) {
            throw new IllegalStateException("Production configuration rejected:\n - " + String.join("\n - ", problems));
        }
    }
}
```

Then delete `failFastIfDefaultSecretsInProd()` from `SecurityConfig.java` together with the fields/constructor params `jwtSecret`, `aesKey`, `blindSecret`, `qrSecret` and the `jakarta.annotation.PostConstruct` import (the guard replaces it).

- [ ] **Step 4: Move the seed and set Flyway locations**

Run: `git mv backend/src/main/resources/db/migration/R__seed_demo.sql backend/src/main/resources/db/seed/R__seed_demo.sql`

In `application.yml` replace `    locations: classpath:db/migration` with:

```yaml
    locations: classpath:db/migration,classpath:db/seed
```

- [ ] **Step 5: Create `application-prod.yml`**

```yaml
server:
  forward-headers-strategy: native
  shutdown: graceful

spring:
  lifecycle:
    timeout-per-shutdown-phase: 20s
  datasource:
    url: ${DB_URL}
    username: ${DB_USER}
    password: ${DB_PASSWORD}
  flyway:
    locations: classpath:db/migration
    clean-disabled: true

springdoc:
  api-docs:
    enabled: false
  swagger-ui:
    enabled: false

management:
  endpoints:
    web:
      exposure:
        include: health
  endpoint:
    health:
      probes:
        enabled: true
      show-details: never

logging:
  structured:
    format:
      console: ecs

safar:
  cors:
    allowed-origin-patterns: ${SAFAR_CORS_ORIGIN_PATTERNS}
  jwt:
    secret: ${JWT_SECRET}
  crypto:
    aes-key: ${DOC_AES_KEY}
    blind-index-secret: ${DOC_BLIND_INDEX_SECRET}
    qr-hmac-secret: ${QR_HMAC_SECRET}
  payment:
    mode: razorpay
    sandbox-allowed: false
    razorpay-key-id: ${RAZORPAY_KEY_ID}
    razorpay-key-secret: ${RAZORPAY_KEY_SECRET}
    razorpay-webhook-secret: ${RAZORPAY_WEBHOOK_SECRET}
  uploads:
    dir: ${SAFAR_UPLOADS_DIR:/data/uploads}
```

(No defaults on secrets: an unset variable fails startup with "Could not resolve placeholder".)

- [ ] **Step 6: Run full backend suite (seed still loads in default profile)**

Run: `cd backend; .\mvnw.cmd -o test`
Expected: all existing tests + new guard/resource tests PASS (except `chainProfileAddressesAreFull20ByteHex`, fixed in Task 8). `PostgisFlywayIntegrationTest` must stay green — proves `db/seed` is still applied outside prod.

- [ ] **Step 7: Commit (config on `block/1-identity`; seed move on `block/5-trust-ai`)**

```bash
git add backend/src/main/resources/application-prod.yml backend/src/main/resources/application.yml backend/src/main/java/com/safar/config/ProductionConfigGuard.java backend/src/main/java/com/safar/config/SecurityConfig.java backend/src/test/java/com/safar/config/ProductionConfigGuardTest.java backend/src/test/java/com/safar/config/ProdProfileResourcesTest.java
git commit -m "feat(block1): add prod profile with fail-fast config guard, graceful shutdown, probes and no swagger"
git add backend/src/main/resources/db/seed/R__seed_demo.sql backend/src/main/resources/db/migration/R__seed_demo.sql
git commit -m "chore(block5): move demo seed to db/seed so it never runs under prod"
```

---

### Task 5: Same-origin web client, dev proxy, configurable map tiles (B2/B3/B4) — fixes A4, R10

**Files:**
- Modify: `web/src/api/axiosClient.js:6-15`, `web/src/api/wsClient.js:6-15`, `web/vite.config.js`
- Create: `web/src/utils/mapTiles.js`
- Modify: `web/src/pages/operator/CabTripsPage.jsx` (TileLayer), `web/src/pages/safety/LiveCommandMapPage.jsx` (TileLayer)
- Create: `web/tests/productionReadiness.test.mjs`

**Interfaces:** Produces `TILE_URL`, `TILE_ATTRIBUTION` exports; build-time env `VITE_TILE_URL`, `VITE_TILE_ATTRIBUTION` (consumed by Task 6 Docker build args).

- [ ] **Step 1: Write the failing test** (`web/tests/productionReadiness.test.mjs`)

```js
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';

const read = (p) => readFileSync(new URL(`../${p}`, import.meta.url), 'utf8');

test('web client is same-origin (no hardcoded :8080) and dev proxies to backend', () => {
  assert.doesNotMatch(read('src/api/axiosClient.js'), /:8080/);
  assert.doesNotMatch(read('src/api/wsClient.js'), /:8080/);
  const vite = read('vite.config.js');
  assert.match(vite, /'\/api'/);
  assert.match(vite, /'\/ws'/);
});

test('map tiles come from one configurable module', () => {
  assert.match(read('src/utils/mapTiles.js'), /VITE_TILE_URL/);
  for (const page of ['src/pages/operator/CabTripsPage.jsx', 'src/pages/safety/LiveCommandMapPage.jsx']) {
    const src = read(page);
    assert.doesNotMatch(src, /tile\.openstreetmap\.org/, page);
    assert.match(src, /TILE_URL/, page);
  }
});
```

- [ ] **Step 2: Run to verify failure**

Run: `cd web; node --test tests/productionReadiness.test.mjs`
Expected: 2 FAIL.

- [ ] **Step 3: Implement**

`axiosClient.js` — replace `resolveApiBaseUrl`:

```js
export function resolveApiBaseUrl() {
  // Same-origin by default: Vite dev proxy locally, Caddy reverse proxy in prod.
  return String(import.meta.env.VITE_API_BASE_URL || '').replace(/\/$/, '');
}
```

`wsClient.js` — replace `resolveWsBrokerUrl`:

```js
export function resolveWsBrokerUrl() {
  if (import.meta.env.VITE_WS_URL) {
    return String(import.meta.env.VITE_WS_URL).replace(/^http/, 'ws');
  }
  const wsProto = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
  return `${wsProto}//${window.location.host}/ws`;
}
```

`vite.config.js`:

```js
import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

const BACKEND = process.env.SAFAR_BACKEND_URL || 'http://localhost:8080';

export default defineConfig({
  plugins: [react()],
  define: {
    global: 'globalThis',
  },
  server: {
    host: true,
    port: 5173,
    strictPort: true,
    proxy: {
      '/api': BACKEND,
      '/actuator': BACKEND,
      '/ws': { target: BACKEND.replace(/^http/, 'ws'), ws: true },
    },
  },
});
```

`web/src/utils/mapTiles.js`:

```js
// shortcut: defaults to the public OSM server (fine for dev/pilot); set VITE_TILE_URL to a paid/self-hosted provider before real traffic.
export const TILE_URL =
  import.meta.env.VITE_TILE_URL || 'https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png';
export const TILE_ATTRIBUTION =
  import.meta.env.VITE_TILE_ATTRIBUTION ||
  '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>';
```

In both map pages add `import { TILE_ATTRIBUTION, TILE_URL } from '../../utils/mapTiles';` and replace each `<TileLayer attribution='…' url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png" />` with:

```jsx
<TileLayer attribution={TILE_ATTRIBUTION} url={TILE_URL} />
```

- [ ] **Step 4: Verify**

Run: `cd web; node --test tests/*.test.mjs; npm run build`
Expected: all tests PASS, build exits 0. Manual: run backend + `npm run dev`, log in at `http://localhost:5173` — API and STOMP go through the proxy (Network tab shows `/api/...` on `:5173`). LAN hotspot demo still works because LAN clients hit Vite, which proxies.

- [ ] **Step 5: Commit**

```bash
git add web/src/api/axiosClient.js web/src/api/wsClient.js web/vite.config.js web/src/utils/mapTiles.js web/src/pages/operator/CabTripsPage.jsx web/src/pages/safety/LiveCommandMapPage.jsx web/tests/productionReadiness.test.mjs
git commit -m "feat(web): same-origin API/WS via dev proxy and configurable map tile provider"
```

---

### Task 6: Container images + Caddy with security headers (B1 backend image, B2 web image) — fixes A3, A5

**Files:**
- Create: `backend/Dockerfile`, `backend/.dockerignore`, `web/Dockerfile`, `web/.dockerignore`, `web/Caddyfile`

**Interfaces:** Produces images `ghcr.io/tushaaaar/safar-backend:<sha>` and `ghcr.io/tushaaaar/safar-web:<sha>` (Task 9 publishes, Task 7 runs). Caddy env: `SAFAR_DOMAIN`, `SAFAR_TILE_IMG_SRC`.

- [ ] **Step 1: `backend/Dockerfile`**

```dockerfile
# syntax=docker/dockerfile:1
FROM eclipse-temurin:25-jdk AS build
WORKDIR /src
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline
COPY src src
RUN ./mvnw -B -q -DskipTests package && cp target/safar-backend-*.jar /app.jar

FROM eclipse-temurin:25-jre
RUN groupadd --system safar && useradd --system --gid safar --home /app safar \
    && mkdir -p /data/uploads && chown -R safar:safar /data
WORKDIR /app
COPY --from=build /app.jar /app/app.jar
USER safar
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError -Duser.timezone=UTC"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
```

`backend/.dockerignore`:

```
target/
uploads/
*.log
.idea/
```

- [ ] **Step 2: `web/Caddyfile`**

```caddyfile
{$SAFAR_DOMAIN} {
	encode zstd gzip

	@backend path /api/* /ws /ws/* /ws-sockjs/* /actuator/health /actuator/health/*
	handle @backend {
		reverse_proxy backend:8080 {
			health_uri /actuator/health/readiness
			health_interval 10s
			health_timeout 3s
		}
	}

	handle {
		root * /srv
		try_files {path} /index.html
		file_server
	}

	@assets path /assets/*
	header @assets Cache-Control "public, max-age=31536000, immutable"

	header {
		Strict-Transport-Security "max-age=31536000; includeSubDomains"
		X-Content-Type-Options "nosniff"
		X-Frame-Options "DENY"
		Referrer-Policy "strict-origin-when-cross-origin"
		Permissions-Policy "camera=(self), geolocation=(self), microphone=()"
		Content-Security-Policy "default-src 'self'; script-src 'self' https://checkout.razorpay.com; frame-src https://api.razorpay.com https://checkout.razorpay.com; connect-src 'self' wss://{$SAFAR_DOMAIN} https://api.razorpay.com https://lumberjack.razorpay.com; img-src 'self' data: blob: {$SAFAR_TILE_IMG_SRC:https://*.tile.openstreetmap.org}; style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; font-src 'self' https://fonts.gstatic.com; media-src 'self' blob:; worker-src 'self' blob:; object-src 'none'; base-uri 'self'; frame-ancestors 'none'"
		-Server
	}
}
```

- [ ] **Step 3: `web/Dockerfile` and `web/.dockerignore`**

```dockerfile
# syntax=docker/dockerfile:1
FROM node:24-alpine AS build
WORKDIR /src
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
ARG VITE_TILE_URL=""
ARG VITE_TILE_ATTRIBUTION=""
ENV VITE_USE_MOCKS=false VITE_DEMO_MODE=false VITE_TILE_URL=$VITE_TILE_URL VITE_TILE_ATTRIBUTION=$VITE_TILE_ATTRIBUTION
RUN npm run build

FROM caddy:2-alpine
COPY Caddyfile /etc/caddy/Caddyfile
COPY --from=build /src/dist /srv
```

```
node_modules/
dist/
.env
.env.*
```

- [ ] **Step 4: Verify both images build**

Run: `docker build -t safar-backend:local backend; docker build -t safar-web:local web`
Expected: both succeed. `docker run --rm safar-web:local caddy validate --config /etc/caddy/Caddyfile --adapter caddyfile` → `Valid configuration` (set `-e SAFAR_DOMAIN=localhost`).

- [ ] **Step 5: Commit**

```bash
git add backend/Dockerfile backend/.dockerignore web/Dockerfile web/.dockerignore web/Caddyfile
git commit -m "build: add non-root backend image and Caddy web image with HTTPS security headers"
```

---

### Task 7: Production compose stack (B1)

**Files:**
- Create: `docker-compose.prod.yml`, `.env.prod.example`

**Interfaces:** Consumes images (Task 6), env names (Task 4), Anvil + deployer (Task 8). Produces the stack used by Tasks 9 and 12.

- [ ] **Step 1: `docker-compose.prod.yml`**

```yaml
name: safar

services:
  postgres:
    image: imresamu/postgis:18-3.6-bookworm
    restart: unless-stopped
    environment:
      POSTGRES_DB: ${POSTGRES_DB}
      POSTGRES_USER: ${POSTGRES_USER}
      POSTGRES_PASSWORD: ${POSTGRES_PASSWORD}
      PGDATA: /var/lib/postgresql/18/docker
    volumes:
      - pgdata:/var/lib/postgresql
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U $${POSTGRES_USER} -d $${POSTGRES_DB}"]
      interval: 5s
      timeout: 5s
      retries: 20

  anvil:
    image: ghcr.io/foundry-rs/foundry:stable
    restart: unless-stopped
    entrypoint: ["anvil", "--host", "0.0.0.0", "--chain-id", "31337", "--state", "/data/anvil-state.json", "--state-interval", "10"]
    volumes:
      - anvil:/data

  chain-deploy:
    image: node:24-alpine
    working_dir: /app
    volumes:
      - ./contracts:/app
    environment:
      BLOCKCHAIN_RPC_URL: http://anvil:8545
    command: sh -c "npm ci --no-audit --no-fund && npx hardhat compile && node scripts/deploy.js"
    depends_on:
      - anvil
    restart: "no"

  backend:
    image: ghcr.io/tushaaaar/safar-backend:${SAFAR_IMAGE_TAG}
    restart: unless-stopped
    env_file: .env.prod
    environment:
      SPRING_PROFILES_ACTIVE: prod,chain
      DB_URL: jdbc:postgresql://postgres:5432/${POSTGRES_DB}
      BLOCKCHAIN_RPC_URL: http://anvil:8545
    volumes:
      - uploads:/data/uploads
    depends_on:
      postgres:
        condition: service_healthy
      chain-deploy:
        condition: service_completed_successfully

  web:
    image: ghcr.io/tushaaaar/safar-web:${SAFAR_IMAGE_TAG}
    restart: unless-stopped
    environment:
      SAFAR_DOMAIN: ${SAFAR_DOMAIN}
    ports:
      - "80:80"
      - "443:443"
      - "443:443/udp"
    volumes:
      - caddy_data:/data
      - caddy_config:/config
    depends_on:
      - backend

volumes:
  pgdata:
  anvil:
  uploads:
  caddy_data:
  caddy_config:
```

Only `web` publishes ports; Postgres and Anvil (which has public dev keys) are reachable only on the internal compose network.

- [ ] **Step 2: `.env.prod.example`** (copy to `/opt/safar/.env.prod` on the server, fill with `openssl rand -base64 48` values; never commit the real file — `.env.*` is already ignored except `*.example`)

```dotenv
SAFAR_DOMAIN=safar.example.in
SAFAR_IMAGE_TAG=main

POSTGRES_DB=safar
POSTGRES_USER=safar
POSTGRES_PASSWORD=CHANGE_ME_openssl_rand_base64_48
DB_USER=safar
DB_PASSWORD=CHANGE_ME_same_as_POSTGRES_PASSWORD

SAFAR_CORS_ORIGIN_PATTERNS=https://safar.example.in
SAFAR_UPLOADS_DIR=/data/uploads

JWT_SECRET=CHANGE_ME_openssl_rand_base64_48
JWT_EXPIRY_HOURS=8
# DOC_AES_KEY and DOC_BLIND_INDEX_SECRET can NEVER be rotated without re-encrypting tourist_profiles. Back them up offline.
# Both CryptoUtil and OtpService derive a 32-byte AES-256 key via SHA-256 when length > 32 bytes, so openssl rand -base64 48 works directly.
DOC_AES_KEY=CHANGE_ME_openssl_rand_base64_48
DOC_BLIND_INDEX_SECRET=CHANGE_ME_openssl_rand_base64_48
QR_HMAC_SECRET=CHANGE_ME_openssl_rand_base64_48

RAZORPAY_KEY_ID=rzp_test_CHANGE_ME
RAZORPAY_KEY_SECRET=CHANGE_ME
RAZORPAY_WEBHOOK_SECRET=CHANGE_ME_openssl_rand_base64_48
SAFAR_RAZORPAY_ROUTE_ENABLED=false

SAFAR_DEVIATION_METERS=500
SAFAR_DEVIATION_SECONDS=120
SAFAR_SIGNAL_LOSS_SECONDS=180
```

- [ ] **Step 3: Verify locally with local images**

Run: `docker compose -f docker-compose.prod.yml config -q` → exit 0. Then with `.env.prod` filled for `SAFAR_DOMAIN=localhost`, retag local images (`docker tag safar-backend:local ghcr.io/tushaaaar/safar-backend:local` and same for web), set `SAFAR_IMAGE_TAG=local`, run `docker compose -f docker-compose.prod.yml --env-file .env.prod up -d`.
Expected: `curl -k https://localhost/actuator/health` → `{"status":"UP"}`; `curl -k -X POST https://localhost/api/auth/login -H "Content-Type: application/json" -d '{"username":"police1","password":"Safar@123"}'` → **401** (demo seed absent); `curl -k https://localhost/swagger-ui.html` → not 200.

- [ ] **Step 4: Commit**

```bash
git add docker-compose.prod.yml .env.prod.example
git commit -m "deploy: add production compose stack (Caddy, backend, PostGIS, persistent Anvil) and env template"
```

---

### Task 8: Fix EVM addresses and env-name drift (B5) — fixes A2

**Files:**
- Modify: `contracts/scripts/deploy.js:4-5`, `backend/src/main/resources/application-chain.yml:4-5`, `backend/src/main/java/com/safar/blockchain/EvmRpcBlockchainIdService.java:33-34`, `.env.example:40-41`, `README.md:43`

**Interfaces:** Correct constants used everywhere: contract `0x5FbDB2315678afecb367f032d93F642f64180aa3`, deployer `0xf39Fd6e51aad88F6F4ce6aB8827279cffFb92266`; env name `BLOCKCHAIN_DEPLOYER_ADDRESS`.

- [ ] **Step 1: Confirm the failing test from Task 4**

Run: `cd backend; .\mvnw.cmd -o test -Dtest="ProdProfileResourcesTest#chainProfileAddressesAreFull20ByteHex"`
Expected: FAIL — `EVM address length` expected 42 but was 41.

- [ ] **Step 2: Replace both constants in all five files**

Run (PowerShell, from repo root):

```powershell
$files = 'contracts/scripts/deploy.js','backend/src/main/resources/application-chain.yml','backend/src/main/java/com/safar/blockchain/EvmRpcBlockchainIdService.java','.env.example','README.md'
foreach ($f in $files) {
  (Get-Content $f -Raw) `
    -replace '0x5FbDB2315678afecb367f032d93F642f64180aa(?![0-9a-fA-F])', '0x5FbDB2315678afecb367f032d93F642f64180aa3' `
    -replace '0xf39Fd6e51aad88F6F4ce6aB8827279cffFb9226(?![0-9a-fA-F])', '0xf39Fd6e51aad88F6F4ce6aB8827279cffFb92266' `
    -replace 'BLOCKCHAIN_SENDER_ADDRESS', 'BLOCKCHAIN_DEPLOYER_ADDRESS' |
    Set-Content -NoNewline $f
}
git grep -n -e "64180aa" -e "fFb9226"
```

Expected: every hit ends in `…64180aa3` / `…fFb92266`.

- [ ] **Step 3: Verify**

Run: `cd backend; .\mvnw.cmd -o test` → all PASS. Then `docker compose up -d` (local dev) and `docker logs safar-hardhat` → `Deployed TouristIdRegistry at 0x5fbdb2315678afecb367f032d93f642f64180aa3`. Start backend with `-Dspring-boot.run.profiles=demo,chain`, issue a tourist at `/safety/booth`, then `/safety/audit` shows **HASH MATCH GREEN** for the new code.

- [ ] **Step 4: Commit (on `block/5-trust-ai`)**

```bash
git add contracts/scripts/deploy.js backend/src/main/resources/application-chain.yml backend/src/main/java/com/safar/blockchain/EvmRpcBlockchainIdService.java .env.example README.md
git commit -m "fix(block5): use full 20-byte EVM contract/deployer addresses and align deployer env name"
```

---

### Task 9: CI hardening, image publishing, deploy workflow, Dependabot (B1) — fixes A7, A10

**Files:**
- Modify: `.github/workflows/ci.yml`
- Create: `.github/workflows/release.yml`, `.github/workflows/deploy.yml`, `.github/dependabot.yml`

**Interfaces:** Deploy needs repo secrets `DEPLOY_HOST`, `DEPLOY_USER`, `DEPLOY_SSH_KEY`; server path `/opt/safar` holding `docker-compose.prod.yml`, `contracts/`, `.env.prod`.

- [ ] **Step 1: `ci.yml` changes**

Replace the web install block with:

```yaml
        run: |
          npm ci --no-audit --no-fund
          npm audit --omit=dev --audit-level=high
          npm run build
          node --test tests/*.test.mjs
```

Replace the contracts run block with:

```yaml
        run: |
          npm ci --no-audit --no-fund
          npx hardhat compile
```

Append a job:

```yaml
  docker-build:
    name: Docker images build
    runs-on: ubuntu-latest
    needs: [backend-test, web-build]
    steps:
      - uses: actions/checkout@v4
      - uses: docker/setup-buildx-action@v3
      - name: Build backend image
        uses: docker/build-push-action@v6
        with:
          context: backend
          push: false
      - name: Build web image
        uses: docker/build-push-action@v6
        with:
          context: web
          push: false
```

- [ ] **Step 2: `release.yml`** (push images on every `main` push)

```yaml
name: SAFAR Release Images

on:
  push:
    branches: [main]

permissions:
  contents: read
  packages: write

jobs:
  publish:
    runs-on: ubuntu-latest
    strategy:
      matrix:
        component: [backend, web]
    steps:
      - uses: actions/checkout@v4
      - uses: docker/setup-buildx-action@v3
      - uses: docker/login-action@v3
        with:
          registry: ghcr.io
          username: ${{ github.actor }}
          password: ${{ secrets.GITHUB_TOKEN }}
      - uses: docker/build-push-action@v6
        with:
          context: ${{ matrix.component }}
          push: true
          tags: |
            ghcr.io/tushaaaar/safar-${{ matrix.component }}:${{ github.sha }}
            ghcr.io/tushaaaar/safar-${{ matrix.component }}:main
```

- [ ] **Step 3: `deploy.yml`** (manual, tag-pinned → rollback = redeploy an older SHA)

```yaml
name: SAFAR Deploy

on:
  workflow_dispatch:
    inputs:
      image_tag:
        description: "Image tag (commit SHA) to deploy"
        required: true

jobs:
  deploy:
    runs-on: ubuntu-latest
    environment: production
    steps:
      - uses: actions/checkout@v4
      - name: Sync compose + contracts to server
        uses: appleboy/scp-action@v0.1.7
        with:
          host: ${{ secrets.DEPLOY_HOST }}
          username: ${{ secrets.DEPLOY_USER }}
          key: ${{ secrets.DEPLOY_SSH_KEY }}
          source: "docker-compose.prod.yml,contracts/package.json,contracts/package-lock.json,contracts/hardhat.config.js,contracts/contracts,contracts/scripts,scripts"
          target: /opt/safar
      - name: Pull and restart
        uses: appleboy/ssh-action@v1.2.0
        with:
          host: ${{ secrets.DEPLOY_HOST }}
          username: ${{ secrets.DEPLOY_USER }}
          key: ${{ secrets.DEPLOY_SSH_KEY }}
          script: |
            set -e
            cd /opt/safar
            sed -i "s/^SAFAR_IMAGE_TAG=.*/SAFAR_IMAGE_TAG=${{ inputs.image_tag }}/" .env.prod
            docker compose -f docker-compose.prod.yml --env-file .env.prod pull backend web
            docker compose -f docker-compose.prod.yml --env-file .env.prod up -d
            sh scripts/smoke-prod.sh "$(grep ^SAFAR_DOMAIN= .env.prod | cut -d= -f2)"
```

- [ ] **Step 4: `.github/dependabot.yml`**

```yaml
version: 2
updates:
  - package-ecosystem: maven
    directory: /backend
    schedule: { interval: weekly }
  - package-ecosystem: npm
    directory: /web
    schedule: { interval: weekly }
  - package-ecosystem: npm
    directory: /contracts
    schedule: { interval: weekly }
  - package-ecosystem: gradle
    directory: /android
    schedule: { interval: weekly }
  - package-ecosystem: github-actions
    directory: /
    schedule: { interval: weekly }
  - package-ecosystem: docker
    directory: /backend
    schedule: { interval: weekly }
  - package-ecosystem: docker
    directory: /web
    schedule: { interval: weekly }
```

- [ ] **Step 5: Verify** — push branch, open PR to `main`; all 4 CI jobs green. After merge, `SAFAR Release Images` publishes both images (GHCR Packages tab shows `:<sha>`).

- [ ] **Step 6: Commit**

```bash
git add .github/workflows/ci.yml .github/workflows/release.yml .github/workflows/deploy.yml .github/dependabot.yml
git commit -m "ci: npm ci + audit, docker build check, GHCR release, manual SSH deploy and Dependabot"
```

---

### Task 10: Gate demo-only UI behind `VITE_DEMO_MODE` (B1 LoginPage, B2 Verify, B3 CabTrips, B4 LiveMap) — fixes R3, R8

**Files:**
- Create: `web/src/utils/appMode.js`
- Modify: `web/src/pages/LoginPage.jsx:60-61,182-243`, `web/src/pages/operator/VerifyTouristPage.jsx:44,222-229`, `web/src/pages/operator/CabTripsPage.jsx:343-352`, `web/src/pages/safety/LiveCommandMapPage.jsx:91-93`, `web/.env.example`
- Modify: `web/tests/productionReadiness.test.mjs` (append test)

**Interfaces:** `export const DEMO_MODE: boolean`. Dev sets `VITE_DEMO_MODE=true` in `web/.env`; Docker build forces `false` (Task 6).

- [ ] **Step 1: Append failing test**

```js
test('demo credentials and demo-only actions are gated by DEMO_MODE', () => {
  assert.match(read('src/utils/appMode.js'), /VITE_DEMO_MODE/);
  const login = read('src/pages/LoginPage.jsx');
  assert.match(login, /useState\(DEMO_MODE \? 'Safar@123' : ''\)/);
  assert.match(login, /\{DEMO_MODE && \(/);
  for (const page of [
    'src/pages/operator/VerifyTouristPage.jsx',
    'src/pages/operator/CabTripsPage.jsx',
    'src/pages/safety/LiveCommandMapPage.jsx',
  ]) {
    assert.match(read(page), /DEMO_MODE/, page);
  }
});
```

- [ ] **Step 2: Run** `cd web; node --test tests/productionReadiness.test.mjs` → new test FAILS.

- [ ] **Step 3: Implement**

`web/src/utils/appMode.js`:

```js
export const DEMO_MODE = String(import.meta.env.VITE_DEMO_MODE ?? 'false').toLowerCase() === 'true';
```

`LoginPage.jsx`: add `import { DEMO_MODE } from '../utils/appMode';`, then

```jsx
  const [username, setUsername] = useState(DEMO_MODE ? 'police1' : '');
  const [password, setPassword] = useState(DEMO_MODE ? 'Safar@123' : '');
```

and wrap the whole right-hand persona card (the `<div className="card" …>` that renders `WORKSPACE_CARDS.map(...)`, lines 182-243) as:

```jsx
        {DEMO_MODE && (
          <div className="card" style={{ display: 'flex', flexDirection: 'column', justifyContent: 'space-between' }}>
            {/* …existing persona launchpad content unchanged… */}
          </div>
        )}
```

Also change the submit button label to `{submitting ? 'Opening Isolated Workspace...' : 'Sign In'}` so the empty username is not echoed.

`VerifyTouristPage.jsx`: import `DEMO_MODE` from `'../../utils/appMode'`; `useState(DEMO_MODE ? SEED_VERIFIED_QR : '')`; wrap the "Load Emily Watson Seed QR" `<button>` in `{DEMO_MODE && ( … )}`.

`CabTripsPage.jsx`: import `DEMO_MODE`; wrap the "Simulate Drive (`P10`)" `<button>` in `{DEMO_MODE && ( … )}`.

`LiveCommandMapPage.jsx`: import `DEMO_MODE`; wrap the "Test Live STOMP SOS" `<button>` in `{DEMO_MODE && ( … )}`.

`PaymentCheckoutModal.jsx`: import `DEMO_MODE` from `'../utils/appMode'`; replace `"Pay ... with Razorpay Test Mode"` with `` `Pay ${formatInrFromPaise(booking.grossPaise)} via Razorpay${paymentOrder.razorpayKeyId?.startsWith('rzp_test_') ? ' (Test)' : ''}` ``, change the offline SDK error message when `!DEMO_MODE` to `'Unable to reach Razorpay Checkout. Check your internet connection and retry.'`, and render the Sandbox `<form>` only when `DEMO_MODE || paymentOrder?.gatewayMode === 'SANDBOX'`.

`web/.env.example`: add line `VITE_DEMO_MODE=true` with comment `# true only for local demos; production images force false`.

- [ ] **Step 4: Verify**

Run: `cd web; node --test tests/*.test.mjs; npm run build` → PASS, exit 0. Manual: without `VITE_DEMO_MODE`, `/login` shows only the sign-in form with empty fields; with `VITE_DEMO_MODE=true` the launchpad returns.

- [ ] **Step 5: Commit**

```bash
git add web/src/utils/appMode.js web/src/pages/LoginPage.jsx web/src/pages/operator/VerifyTouristPage.jsx web/src/pages/operator/CabTripsPage.jsx web/src/pages/safety/LiveCommandMapPage.jsx web/.env.example web/tests/productionReadiness.test.mjs
git commit -m "feat(web): hide demo credentials and demo-only actions unless VITE_DEMO_MODE=true"
```

---

### Task 11: Android release hardening (B3 shell, B1 LoginActivity) — fixes R7, A11

**Files:**
- Modify: `android/app/src/main/res/xml/network_security_config.xml`
- Create: `android/app/src/debug/res/xml/network_security_config.xml`
- Modify: `android/app/build.gradle`, `android/app/src/main/java/com/safar/net/SessionManager.java:19`, `android/app/src/main/java/com/safar/ui/LoginActivity.java:81-91`
- Modify: `.gitignore` (add `android/keystore.properties`)
- Modify: `web/tests/gateG3AndroidAndProofSuite.test.mjs` (append test)

**Interfaces:** Gradle property `safarApiBaseUrl` (release) → `BuildConfig.API_BASE_URL`. Signing from `android/keystore.properties` keys `storeFile, storePassword, keyAlias, keyPassword`.

- [ ] **Step 1: Append failing node test**

```js
test('android release blocks cleartext and reads API base URL from BuildConfig', () => {
  const read = (p) => readFileSync(new URL(`../../${p}`, import.meta.url), 'utf8');
  assert.match(read('android/app/src/main/res/xml/network_security_config.xml'), /cleartextTrafficPermitted="false"/);
  assert.match(read('android/app/src/debug/res/xml/network_security_config.xml'), /cleartextTrafficPermitted="true"/);
  assert.match(read('android/app/build.gradle'), /buildConfigField\s+"String",\s*"API_BASE_URL"/);
  assert.match(read('android/app/src/main/java/com/safar/net/SessionManager.java'), /BuildConfig\.API_BASE_URL/);
});
```

(Add `import { readFileSync } from 'node:fs';` at the top if not already imported.)

- [ ] **Step 2: Run** `cd web; node --test tests/gateG3AndroidAndProofSuite.test.mjs` → new test FAILS.

- [ ] **Step 3: Implement**

`src/main/res/xml/network_security_config.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<network-security-config>
    <base-config cleartextTrafficPermitted="false">
        <trust-anchors>
            <certificates src="system" />
        </trust-anchors>
    </base-config>
</network-security-config>
```

`src/debug/res/xml/network_security_config.xml`: same content with `cleartextTrafficPermitted="true"` (debug build overrides main resource).

`android/app/build.gradle` — inside `android { … }`:

```groovy
    buildFeatures {
        buildConfig true
    }

    def keystorePropsFile = rootProject.file('keystore.properties')
    def keystoreProps = new Properties()
    if (keystorePropsFile.exists()) {
        keystorePropsFile.withInputStream { keystoreProps.load(it) }
    }

    signingConfigs {
        release {
            if (keystorePropsFile.exists()) {
                storeFile rootProject.file(keystoreProps['storeFile'])
                storePassword keystoreProps['storePassword']
                keyAlias keystoreProps['keyAlias']
                keyPassword keystoreProps['keyPassword']
            }
        }
    }
```

and in the existing `buildTypes`:

```groovy
        release {
            minifyEnabled true
            proguardFiles getDefaultProguardFile('proguard-android-optimize.txt'), 'proguard-rules.pro'
            buildConfigField "String", "API_BASE_URL", "\"${project.findProperty('safarApiBaseUrl') ?: 'https://safar.example.in/'}\""
            if (rootProject.file('keystore.properties').exists()) {
                signingConfig signingConfigs.release
            }
        }
        debug {
            minifyEnabled false
            buildConfigField "String", "API_BASE_URL", "\"http://10.0.2.2:8080/\""
        }
```

(Keep any existing `proguardFiles` line exactly as it is in the file; only add the `buildConfigField` and `signingConfig` lines.)

`SessionManager.java`:
1. Set `private static final String DEFAULT_BASE_URL = com.safar.BuildConfig.API_BASE_URL;`.
2. Encrypt `KEY_JWT` and `KEY_QR_TOKEN` at rest using Android Keystore `AES/GCM/NoPadding` (`KeyStore.getInstance("AndroidKeyStore")`, alias `"safar_session_aes256"`, 12-byte random IV prepended and Base64-encoded before writing to `SharedPreferences`, falling back gracefully in JVM unit tests where `AndroidKeyStore` is absent).
3. Gate all demo identity fallbacks behind `BuildConfig.DEBUG`:
   - `getUsername()` → `prefs.getString(KEY_USERNAME, com.safar.BuildConfig.DEBUG ? "tourist1" : "")`
   - `getTouristCode()` → `prefs.getString(KEY_TOURIST_CODE, com.safar.BuildConfig.DEBUG ? "SAFAR-2026-0001" : "")`
   - `getFullName()` → `prefs.getString(KEY_FULL_NAME, com.safar.BuildConfig.DEBUG ? "Emily Watson" : "")`
   - `getCachedQrToken()` → decrypts stored `KEY_QR_TOKEN`, returning Emily Watson's seed QR token **only** when `com.safar.BuildConfig.DEBUG` is `true` (otherwise `""`).

`LoginActivity.java`:
- Only prefill `usernameInput.setText("tourist1")` and `passwordInput.setText("Safar@123")` when `com.safar.BuildConfig.DEBUG` is `true`.
- Only show `serverUrlBadge` and `switchServerBtn` when `com.safar.BuildConfig.DEBUG` is `true` (`View.GONE` in release builds).

`BookingPaymentActivity.java`:
- Render `sandboxBtn` (`"Pay via Offline Sandbox Escrow"`) **only** when `com.safar.BuildConfig.DEBUG && "SANDBOX".equalsIgnoreCase(gatewayMode)`.
- Label the Razorpay button `"Pay with Razorpay"` when `razorpayKey != null && razorpayKey.startsWith("rzp_live_")`, or `"Pay with Razorpay (Test Mode)"` for `rzp_test_*`.

`.gitignore` add: `android/keystore.properties`.

- [ ] **Step 4: Verify** — `cd web; node --test tests/*.test.mjs` → PASS. In Android Studio: `Build > Build Bundle(s)/APK(s)` for `debug` succeeds; `./gradlew assembleRelease -PsafarApiBaseUrl=https://<domain>/` (with `keystore.properties`) produces a signed APK that refuses `http://` URLs.

- [ ] **Step 5: Commit (B3 files on `block/3-tracking`, LoginActivity on `block/1-identity`)**

```bash
git add android/app/src/main/res/xml/network_security_config.xml android/app/src/debug/res/xml/network_security_config.xml android/app/build.gradle android/app/src/main/java/com/safar/net/SessionManager.java .gitignore web/tests/gateG3AndroidAndProofSuite.test.mjs
git commit -m "feat(block3): release builds block cleartext, use BuildConfig API URL and optional keystore signing"
git add android/app/src/main/java/com/safar/ui/LoginActivity.java
git commit -m "feat(block1): hide backend URL editor in Android release builds"
```

---

### Task 12: Operations — staff provisioning, backups, smoke test, runbook (B1) — fixes A8, A9

**Files:**
- Create: `scripts/create-staff-user.sql`, `scripts/backup-db.sh`, `scripts/restore-db.sh`, `scripts/smoke-prod.sh`, `docs/DEPLOYMENT.md`
- Modify: `README.md` (add "Production deployment → docs/DEPLOYMENT.md" link under Quick Start)

**Interfaces:** Consumes the compose stack (Task 7). `smoke-prod.sh <domain>` is called by `deploy.yml` (Task 9).

- [ ] **Step 1: `scripts/create-staff-user.sql`** (bcrypt via pgcrypto; `$2a$` hashes are accepted by Spring `BCryptPasswordEncoder`)

```sql
-- Usage (on server):
-- docker compose -f docker-compose.prod.yml exec -T postgres psql -U safar -d safar \
--   -v username=police.shillong -v password='LongRandomPass!' -v role=SAFETY -v sub_role=POLICE \
--   -v org_name='' -v org_category='' -v org_city='' -v org_gstin='' < scripts/create-staff-user.sql
-- For operators: role=OPERATOR, sub_role=HOTEL|CAB|BIKE and fill org_* (org_category must equal sub_role).
\set ON_ERROR_STOP on
CREATE EXTENSION IF NOT EXISTS pgcrypto;
BEGIN;
WITH new_user AS (
    INSERT INTO users (id, username, password_hash, role, sub_role, active)
    VALUES (gen_random_uuid(), :'username', crypt(:'password', gen_salt('bf', 10)), :'role', NULLIF(:'sub_role', ''), TRUE)
    RETURNING id
)
INSERT INTO operator_orgs (id, owner_user_id, org_name, category, city, gstin, razorpay_linked_account_id, verified_badge)
SELECT gen_random_uuid(), new_user.id, :'org_name', :'org_category', :'org_city', NULLIF(:'org_gstin', ''), NULL, TRUE
FROM new_user
WHERE :'role' = 'OPERATOR';
COMMIT;
SELECT username, role, sub_role FROM users WHERE username = :'username';
```

- [ ] **Step 2: `scripts/backup-db.sh` and `scripts/restore-db.sh` (PostgreSQL + Anvil ledger + `/data/uploads` KYC photos)**

```sh
#!/bin/sh
# Daily: crontab -e ->  15 2 * * * /opt/safar/scripts/backup-db.sh >> /var/log/safar-backup.log 2>&1
set -eu
cd /opt/safar
mkdir -p backups
STAMP=$(date -u +%Y%m%dT%H%M%SZ)
docker compose -f docker-compose.prod.yml --env-file .env.prod exec -T postgres \
  pg_dump -U "${POSTGRES_USER:-safar}" -d "${POSTGRES_DB:-safar}" -Fc > "backups/safar-$STAMP.dump"
docker compose -f docker-compose.prod.yml --env-file .env.prod cp anvil:/data/anvil-state.json "backups/anvil-$STAMP.json" || true
docker compose -f docker-compose.prod.yml --env-file .env.prod exec -T backend \
  tar -czf - -C /data uploads > "backups/uploads-$STAMP.tar.gz"
find backups -type f -mtime +14 -delete
echo "backup ok $STAMP"
```

```sh
#!/bin/sh
# Usage: scripts/restore-db.sh backups/safar-YYYYmmddTHHMMSSZ.dump [backups/uploads-YYYYmmddTHHMMSSZ.tar.gz]
set -eu
cd /opt/safar
test -f "$1"
docker compose -f docker-compose.prod.yml --env-file .env.prod stop backend
docker compose -f docker-compose.prod.yml --env-file .env.prod exec -T postgres \
  pg_restore -U "${POSTGRES_USER:-safar}" -d "${POSTGRES_DB:-safar}" --clean --if-exists < "$1"
docker compose -f docker-compose.prod.yml --env-file .env.prod start backend
if [ -n "${2:-}" ] && [ -f "$2" ]; then
  docker compose -f docker-compose.prod.yml --env-file .env.prod exec -T backend \
    tar -xzf - -C /data < "$2"
fi
echo "restore ok"
```

- [ ] **Step 3: `scripts/smoke-prod.sh`**

```sh
#!/bin/sh
# Usage: scripts/smoke-prod.sh safar.example.in
set -eu
D="$1"
for i in $(seq 1 30); do
  curl -fsS "https://$D/actuator/health" | grep -q '"UP"' && break
  sleep 4
done
curl -fsS "https://$D/actuator/health" | grep -q '"UP"'
curl -fsSI "https://$D/" | grep -qi 'strict-transport-security'
curl -fsSI "https://$D/" | grep -qi 'content-security-policy'
CODE=$(curl -s -o /dev/null -w '%{http_code}' -X POST "https://$D/api/auth/login" \
  -H 'Content-Type: application/json' -d '{"username":"police1","password":"Safar@123"}')
[ "$CODE" = "401" ] || { echo "demo account reachable (HTTP $CODE)"; exit 1; }
CODE=$(curl -s -o /dev/null -w '%{http_code}' "https://$D/v3/api-docs")
[ "$CODE" != "200" ] || { echo "OpenAPI exposed"; exit 1; }
echo "smoke ok"
```

- [ ] **Step 4: `docs/DEPLOYMENT.md`** — must contain these sections with these exact commands:

```markdown
# SAFAR Production Deployment Runbook

## 1. Server
- Ubuntu 24.04 LTS, 2 vCPU / 4 GB RAM / 40 GB SSD minimum, region ap-south-1 (Mumbai) or nearest.
- Firewall: allow 22 (your IP only), 80, 443 (TCP+UDP). Nothing else.
- Install Docker Engine + compose plugin: https://docs.docker.com/engine/install/ubuntu/
- `sudo mkdir -p /opt/safar && sudo chown $USER /opt/safar`

## 2. DNS
- A record `safar.<your-domain>` -> server IP. Caddy obtains the TLS certificate automatically on first start.

## 3. Secrets
- `cp .env.prod.example /opt/safar/.env.prod && chmod 600 /opt/safar/.env.prod`
- Generate each secret: `openssl rand -base64 48`
- Store a sealed offline copy of DOC_AES_KEY and DOC_BLIND_INDEX_SECRET: losing them makes every stored identity document unrecoverable.

## 4. GitHub
- Repo secrets: DEPLOY_HOST, DEPLOY_USER, DEPLOY_SSH_KEY. Environment `production` with required reviewer = Tushar.
- GHCR packages `safar-backend`, `safar-web`: set visibility or add server `docker login ghcr.io` with a read-only PAT.

## 5. First deploy
- Actions -> "SAFAR Deploy" -> image_tag = latest main commit SHA.
- Create staff: see `scripts/create-staff-user.sql` header.
- Razorpay Dashboard -> Webhooks -> URL `https://<domain>/api/payments/razorpay/webhook`, secret = RAZORPAY_WEBHOOK_SECRET, events `payment.captured`, `payment.failed`.

## 6. Daily operations
- Backups: cron `scripts/backup-db.sh` (02:15 UTC), copy `/opt/safar/backups` off-server weekly.
- Logs: `docker compose -f docker-compose.prod.yml logs -f backend` (ECS JSON).
- Smoke: `sh scripts/smoke-prod.sh <domain>`.

## 7. Rollback
- Re-run "SAFAR Deploy" with the previous good SHA. Flyway migrations are forward-only: never deploy a SHA older than the last applied `V*` migration without restoring a backup.

## 8. Horizontal Scaling & Multi-Chain Notes
- Multi-replica ready: scale backend horizontally via `docker compose -f docker-compose.prod.yml --env-file .env.prod up -d --scale backend=2` (advisory locks, PostgreSQL `LISTEN/NOTIFY` STOMP relay, and DB rate limiting prevent duplicate scheduled tasks or split-brain alerts).
- Blockchain: runs against persistent internal Anvil by default, or any public/permissioned EVM RPC (Polygon, Sepolia, Base, Besu) by setting `BLOCKCHAIN_RPC_URL`, `BLOCKCHAIN_CONTRACT_ADDRESS`, and `BLOCKCHAIN_SIGNER_PRIVATE_KEY` in `.env.prod`.
- Razorpay Live Mode requires business KYC; Test Mode keys work for pilots.
```

- [ ] **Step 5: Verify** — on the local prod stack from Task 7: run `create-staff-user.sql` for `police.test`, log in via `https://localhost` → lands on `/safety/map`; `sh scripts/backup-db.sh` creates `.dump` + `uploads-*.tar.gz`; `sh scripts/smoke-prod.sh localhost` prints `smoke ok`.

- [ ] **Step 6: Commit**

```bash
git add scripts/create-staff-user.sql scripts/backup-db.sh scripts/restore-db.sh scripts/smoke-prod.sh docs/DEPLOYMENT.md README.md
git commit -m "ops: add staff provisioning, DB/chain/photo backup-restore, prod smoke test and deployment runbook"
```

---

### Task 13: Idempotent `payment.captured` webhook reconciliation & Jackson 3 zero-deprecation (B5 + B2) — fixes A12, R12

**Files:**
- Modify: `backend/src/main/java/com/safar/marketplace/BookingQueryService.java`
- Modify: `backend/src/main/java/com/safar/marketplace/BookingQueryServiceImpl.java`
- Modify: `backend/src/main/java/com/safar/billing/RazorpayWebhookService.java`
- Create: `backend/src/test/java/com/safar/billing/RazorpayWebhookServiceTest.java`

**Interfaces:**
- Produces on `BookingQueryService`: `default void markBookingConfirmedIfPending(UUID bookingId) {}`.
- `RazorpayWebhookService` reconciles `payment.captured` idempotently (posts 4-account double-entry ledger + escrow settlement + marks booking `CONFIRMED` even if tourist loses 4G or closes tab before frontend callback) and replaces deprecated Jackson 3 `JsonNode#asText()` with `asString("")`.

- [ ] **Step 1: Write the failing test** (`RazorpayWebhookServiceTest.java`)

```java
package com.safar.billing;

import com.safar.marketplace.BookingQueryService;
import com.safar.marketplace.BookingSummaryView;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class RazorpayWebhookServiceTest {

    private static final String SECRET = "webhook-unit-test-secret-at-least-32-bytes";

    @Test
    void paymentCapturedWebhookReconcilesTransactionLedgerEscrowAndBookingIdempotently() {
        PaymentTransactionRepository txRepo = mock(PaymentTransactionRepository.class);
        CommissionLedgerService ledger = mock(CommissionLedgerService.class);
        SettlementService settlements = mock(SettlementService.class);
        BookingQueryService bookings = mock(BookingQueryService.class);

        UUID bookingId = UUID.randomUUID();
        UUID touristId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        PaymentTransaction tx = new PaymentTransaction(
                UUID.randomUUID(), bookingId, touristId, "RAZORPAY", "order_rzp_1001", 400_000L, "INR");

        when(txRepo.findByGatewayOrderId("order_rzp_1001")).thenReturn(Optional.of(tx));
        when(bookings.findById(bookingId)).thenReturn(Optional.of(new BookingSummaryView(
                bookingId, "BK-2026-001", touristId, orgId, UUID.randomUUID(), "HOTEL", null, 400_000L, "PENDING_PAYMENT")));
        CommissionQuote quote = new CommissionQuote("HOTEL", 400_000L, 1200, 48_000L, 8_640L, 2_000L, 341_360L);
        when(ledger.quote("HOTEL", 400_000L)).thenReturn(quote);

        RazorpayWebhookService svc = new RazorpayWebhookService(SECRET, txRepo, ledger, settlements, bookings);

        String body = """
                {"event":"payment.captured","payload":{"payment":{"entity":{"id":"pay_rzp_9001","order_id":"order_rzp_1001","amount":400000}}}}
                """.trim();
        String sig = new SandboxPaymentGateway(SECRET).signRawPayload(body);

        var res1 = svc.handleWebhook(body, sig);
        assertThat(res1).containsEntry("status", "OK").containsEntry("event", "payment.captured");
        assertThat(tx.getStatus()).isEqualTo("CAPTURED");
        assertThat(tx.getGatewayPaymentId()).isEqualTo("pay_rzp_9001");
        verify(ledger, times(1)).postBookingCaptureEntries(eq(bookingId), any(), eq(quote));
        verify(settlements, times(1)).createOrGetEscrowSettlement(bookingId, orgId, quote);
        verify(bookings, times(1)).markBookingConfirmedIfPending(bookingId);

        // Second replay of identical webhook must NOT post duplicate ledger entries
        svc.handleWebhook(body, sig);
        verify(ledger, times(1)).postBookingCaptureEntries(eq(bookingId), any(), eq(quote));
    }

    @Test
    void rejectsAmountMismatchOnCapturedWebhook() {
        PaymentTransactionRepository txRepo = mock(PaymentTransactionRepository.class);
        UUID bookingId = UUID.randomUUID();
        PaymentTransaction tx = new PaymentTransaction(
                UUID.randomUUID(), bookingId, UUID.randomUUID(), "RAZORPAY", "order_rzp_bad", 400_000L, "INR");
        when(txRepo.findByGatewayOrderId("order_rzp_bad")).thenReturn(Optional.of(tx));

        RazorpayWebhookService svc = new RazorpayWebhookService(
                SECRET, txRepo, mock(CommissionLedgerService.class), mock(SettlementService.class), mock(BookingQueryService.class));
        String body = """
                {"event":"payment.captured","payload":{"payment":{"entity":{"id":"pay_1","order_id":"order_rzp_bad","amount":100}}}}
                """.trim();
        String sig = new SandboxPaymentGateway(SECRET).signRawPayload(body);

        assertThatThrownBy(() -> svc.handleWebhook(body, sig))
                .isInstanceOf(ResponseStatusException.class);
    }
}
```

- [ ] **Step 2: Run test to verify failure**

Run: `cd backend; .\mvnw.cmd -o test -Dtest=RazorpayWebhookServiceTest`
Expected: COMPILATION ERROR — 5-arg `RazorpayWebhookService` constructor & `markBookingConfirmedIfPending` missing.

- [ ] **Step 3: Implement**

In `BookingQueryService.java` add:

```java
    default void markBookingConfirmedIfPending(UUID bookingId) {
    }
```

In `BookingQueryServiceImpl.java` implement:

```java
    @Override
    @Transactional
    public void markBookingConfirmedIfPending(UUID bookingId) {
        if (bookingId == null) {
            return;
        }
        bookingRepository.findById(bookingId).ifPresent(booking -> {
            if ("PENDING_PAYMENT".equalsIgnoreCase(booking.getStatus())) {
                booking.setStatus("CONFIRMED");
                bookingRepository.save(booking);
            }
        });
    }
```

In `RazorpayWebhookService.java` replace deprecated `asText()` with `asString("")` and add `payment.captured` reconciliation:

```java
package com.safar.billing;

import com.safar.marketplace.BookingQueryService;
import com.safar.marketplace.BookingSummaryView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;

@Service
public class RazorpayWebhookService {

    private final byte[] webhookSecretBytes;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final CommissionLedgerService commissionLedgerService;
    private final SettlementService settlementService;
    private final BookingQueryService bookingQueryService;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Autowired
    public RazorpayWebhookService(
            @Value("${safar.payment.razorpay-webhook-secret:safar-dev-only-razorpay-webhook-secret}") String webhookSecret,
            PaymentTransactionRepository paymentTransactionRepository,
            CommissionLedgerService commissionLedgerService,
            SettlementService settlementService,
            BookingQueryService bookingQueryService
    ) {
        this.webhookSecretBytes = webhookSecret.getBytes(StandardCharsets.UTF_8);
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.commissionLedgerService = commissionLedgerService;
        this.settlementService = settlementService;
        this.bookingQueryService = bookingQueryService;
    }

    @Transactional
    public Map<String, String> handleWebhook(String rawBody, String signatureHeader) {
        if (rawBody == null || signatureHeader == null || signatureHeader.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing Razorpay webhook signature");
        }
        String expectedSig = SandboxPaymentGateway.computeHmacHex(webhookSecretBytes, rawBody);
        if (!SandboxPaymentGateway.constantTimeEquals(expectedSig, signatureHeader.trim())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid Razorpay webhook HMAC signature");
        }

        JsonNode root = jsonMapper.readTree(rawBody);
        String event = textOrNull(root.get("event"));
        if (event == null) event = "unknown";

        JsonNode entity = root.path("payload").path("payment").path("entity");
        String orderId = textOrNull(entity.get("order_id"));
        String paymentId = textOrNull(entity.get("id"));

        if ("payment.captured".equalsIgnoreCase(event) && orderId != null && !orderId.isBlank()) {
            final String resolvedPayId = (paymentId != null && !paymentId.isBlank()) ? paymentId : "pay_webhook";
            paymentTransactionRepository.findByGatewayOrderId(orderId).ifPresent(tx -> {
                long webhookAmount = entity.path("amount").asLong(tx.getAmountPaise());
                if (webhookAmount != tx.getAmountPaise()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Webhook amount mismatch for order " + orderId);
                }
                if (!"CAPTURED".equalsIgnoreCase(tx.getStatus())) {
                    tx.setGatewayPaymentId(resolvedPayId);
                    tx.setGatewaySignature(signatureHeader.trim());
                    tx.setStatus("CAPTURED");
                    tx.setCapturedAt(Instant.now());
                    paymentTransactionRepository.save(tx);

                    BookingSummaryView b = bookingQueryService.findById(tx.getBookingId()).orElse(null);
                    if (b != null) {
                        CommissionQuote quote = commissionLedgerService.quote(b.category(), tx.getAmountPaise());
                        commissionLedgerService.postBookingCaptureEntries(
                                tx.getBookingId(), "Webhook " + orderId + " / " + resolvedPayId, quote);
                        settlementService.createOrGetEscrowSettlement(tx.getBookingId(), b.orgId(), quote);
                    }
                }
                bookingQueryService.markBookingConfirmedIfPending(tx.getBookingId());
            });
        } else if ("payment.failed".equalsIgnoreCase(event) && orderId != null && !orderId.isBlank()) {
            paymentTransactionRepository.findByGatewayOrderId(orderId).ifPresent(tx -> {
                if (!"CAPTURED".equalsIgnoreCase(tx.getStatus())) {
                    tx.setStatus("FAILED");
                    if (paymentId != null && !paymentId.isBlank()) {
                        tx.setGatewayPaymentId(paymentId);
                    }
                    paymentTransactionRepository.save(tx);
                }
            });
        } else if ("refund.processed".equalsIgnoreCase(event) && orderId != null && !orderId.isBlank()) {
            paymentTransactionRepository.findByGatewayOrderId(orderId).ifPresent(tx -> {
                tx.setStatus("REFUNDED");
                tx.setCapturedAt(Instant.now());
                paymentTransactionRepository.save(tx);
            });
        }

        return Map.of("status", "OK", "event", event);
    }

    private static String textOrNull(JsonNode node) {
        return (node == null || node.isNull()) ? null : node.asString("");
    }
}
```

- [ ] **Step 4: Run tests & verify zero deprecation warnings**

Run: `cd backend; .\mvnw.cmd -o test -Dtest="RazorpayWebhookServiceTest,BlockchainAuditAnomalyAndRevenueTest"`
Expected: PASS, and `javac` emits zero deprecation warnings on `RazorpayWebhookService.java`.

- [ ] **Step 5: Commit (`block/2-operator` for `BookingQueryService*`, `block/5-trust-ai` for `RazorpayWebhookService*`)**

```bash
git add backend/src/main/java/com/safar/marketplace/BookingQueryService.java backend/src/main/java/com/safar/marketplace/BookingQueryServiceImpl.java
git commit -m "feat(block2): add markBookingConfirmedIfPending for asynchronous webhook capture"
git add backend/src/main/java/com/safar/billing/RazorpayWebhookService.java backend/src/test/java/com/safar/billing/RazorpayWebhookServiceTest.java
git commit -m "fix(block5): reconcile payment.captured webhooks idempotently and eliminate Jackson 3 deprecation"
```

---

### Task 14: `HttpOnly` cookie session, server-side logout revocation, CSRF header check & `500` error sanitizer (B1 + B2) — fixes A13

**Files:**
- Create: `backend/src/main/resources/db/migration/V11__auth_revocation_and_ratelimit.sql`
- Create: `backend/src/main/java/com/safar/auth/RevokedTokenService.java`
- Modify: `backend/src/main/java/com/safar/auth/AuthController.java`, `JwtAuthFilter.java`, `StompJwtChannelInterceptor.java`, `backend/src/main/java/com/safar/config/SecurityConfig.java`, `backend/src/main/java/com/safar/common/GlobalExceptionHandler.java`
- Modify: `web/src/api/axiosClient.js`, `web/src/auth/AuthContext.jsx`
- Create: `backend/src/test/java/com/safar/auth/CookieLogoutAndErrorSanitizerTest.java`

**Interfaces:**
- Cookie name: `safar_access_token` (`HttpOnly; Path=/; SameSite=Strict`; `Secure` when `prod` profile is active).
- Custom CSRF defense header on cookie-authenticated `POST`/`PUT`/`PATCH`/`DELETE`: `X-Requested-With: SAFAR-Web` (added to `SecurityConfig` CORS `allowedHeaders`).
- `POST /api/auth/logout`: hashes active token (`SHA-256`), records it in `revoked_tokens` (with in-memory fallback when `JdbcTemplate` is mocked in unit tests), and clears `safar_access_token`.

- [ ] **Step 1: Write `V11__auth_revocation_and_ratelimit.sql`**

```sql
CREATE TABLE IF NOT EXISTS revoked_tokens (
    token_sha256 VARCHAR(64) PRIMARY KEY,
    expires_at   TIMESTAMPTZ NOT NULL,
    revoked_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_revoked_tokens_expires_at
    ON revoked_tokens (expires_at);

CREATE TABLE IF NOT EXISTS login_rate_limits (
    ip_key            VARCHAR(64) PRIMARY KEY,
    window_started_at TIMESTAMPTZ NOT NULL,
    attempt_count     INT         NOT NULL
);
```

- [ ] **Step 2: Write the failing test** (`CookieLogoutAndErrorSanitizerTest.java`)

Tests 3 behaviors:
1. `POST /api/auth/login` emits `Set-Cookie: safar_access_token=...; HttpOnly; SameSite=Strict`, and subsequent `GET /api/auth/me` succeeds with **only** that cookie (no `Authorization` header).
2. State-mutating `POST /api/auth/logout` with cookie **without** `X-Requested-With: SAFAR-Web` returns `403`, **with** `X-Requested-With: SAFAR-Web` returns `200`, clears cookie (`Max-Age=0`), and immediately invalidates the token on subsequent `Bearer` or cookie calls (`401`).
3. An unexpected `RuntimeException("SELECT * FROM secret_table")` thrown inside a controller returns `500` `{"status":500,"error":"INTERNAL_SERVER_ERROR","message":"An unexpected server error occurred"}` with **zero** SQL/internal message leakage.

- [ ] **Step 3: Implement `RevokedTokenService`, cookie extraction + CSRF header guard, `POST /api/auth/logout`, `GlobalExceptionHandler` catch-all, and web `withCredentials: true`**

1. `RevokedTokenService.java`: computes `SHA-256` hex of raw JWT, stores in `revoked_tokens` via `ObjectProvider<JdbcTemplate>` (plus bounded 10,000-entry `ConcurrentHashMap<String, Instant>` hot cache so checks take O(1) and unit tests without DB still enforce revocation), and purges expired rows periodically.
2. `JwtAuthFilter.java`: checks `Authorization: Bearer` first; if absent, reads `safar_access_token` cookie. If authenticated via cookie and HTTP method is not `GET`/`HEAD`/`OPTIONS`, requires `"SAFAR-Web".equals(request.getHeader("X-Requested-With"))` (otherwise returns `403` JSON). Checks `!revokedTokenService.isRevoked(rawToken)`.
3. `StompJwtChannelInterceptor.java`: also checks `!revokedTokenService.isRevoked(token)` on `CONNECT` (when `RevokedTokenService` is provided) and supports cookie handshake attribute fallback via a lightweight `HttpSessionHandshakeInterceptor`-style cookie copy on `/ws`.
4. `AuthController.java`: emits `Set-Cookie` on `/login` and implements `@PostMapping("/logout")` returning `{"status":"LOGGED_OUT"}`.
5. `GlobalExceptionHandler.java`: adds `@ExceptionHandler(Exception.class)` logging `log.error("Unhandled exception on {} {}", request.getMethod(), request.getRequestURI(), ex)` and returning `ApiErrorResponse.of(500, "INTERNAL_SERVER_ERROR", "An unexpected server error occurred", request.getRequestURI())`.
6. `SecurityConfig.java`: adds `"X-Requested-With"` to `cors.setAllowedHeaders(...)` and permits `/api/auth/logout` under `authenticated()`.
7. `web/src/api/axiosClient.js` & `AuthContext.jsx`: sets `withCredentials: true` and `'X-Requested-With': 'SAFAR-Web'`; calls `axiosClient.post('/api/auth/logout').catch(() => {})` on logout; in `!DEMO_MODE` omits writing raw JWT to `localStorage` (stores `'cookie-session'` sentinel so `AuthProvider` bootstraps via `HttpOnly` cookie while Android & dev tools still work seamlessly).

- [ ] **Step 4: Run tests**

Run: `cd backend; .\mvnw.cmd -o test; cd ..\web; node --test tests/*.test.mjs; npm run build`
Expected: ALL backend + web tests PASS.

- [ ] **Step 5: Commit (`block/1-identity` backend, `block/2-operator` web)**

```bash
git add backend/src/main/resources/db/migration/V11__auth_revocation_and_ratelimit.sql backend/src/main/java/com/safar/auth/RevokedTokenService.java backend/src/main/java/com/safar/auth/AuthController.java backend/src/main/java/com/safar/auth/JwtAuthFilter.java backend/src/main/java/com/safar/auth/StompJwtChannelInterceptor.java backend/src/main/java/com/safar/config/SecurityConfig.java backend/src/main/java/com/safar/common/GlobalExceptionHandler.java backend/src/test/java/com/safar/auth/CookieLogoutAndErrorSanitizerTest.java
git commit -m "feat(block1): add HttpOnly cookie auth, server-side logout token revocation, CSRF guard and 500 sanitizer"
git add web/src/api/axiosClient.js web/src/auth/AuthContext.jsx
git commit -m "feat(block2): use HttpOnly cookie credentials and X-Requested-With CSRF header in web client"
```

---

### Task 15: Multi-replica horizontal scaling (`--scale backend=N`) & bounded memory safety (B1 + B3 + B4) — fixes A14

**Files:**
- Create: `backend/src/main/java/com/safar/common/PostgresClusterLocks.java`
- Modify: `backend/src/main/java/com/safar/incident/SignalLossScheduler.java`, `backend/src/main/java/com/safar/touristid/ChainOutboxWorker.java`
- Modify: `backend/src/main/java/com/safar/auth/LoginRateLimitFilter.java`, `backend/src/main/java/com/safar/auth/UserStatusCache.java`
- Modify: `backend/src/main/java/com/safar/incident/IncidentBroadcaster.java`
- Create: `backend/src/test/java/com/safar/common/ClusterScalingSafetyTest.java`

**Interfaces:**
- `PostgresClusterLocks.tryRunLocked(long lockKey, Runnable task)`: acquires `SELECT pg_try_advisory_xact_lock(?)` inside a transaction when running on PostgreSQL (falls back to direct execution when `JdbcTemplate` is absent in unit tests).
- `LoginRateLimitFilter`: uses atomic PostgreSQL `INSERT INTO login_rate_limits ... ON CONFLICT (ip_key) DO UPDATE` when `JdbcTemplate` is available in `prod`, and caps the in-memory `attemptsByIp` map at `10_000` entries (evicting expired buckets before inserting) so spoofed IPs can never cause `OutOfMemoryError`.
- `UserStatusCache`: caps `cache` at `10_000` entries and uses `5s` TTL under `prod` profile (`15s` default).
- `IncidentBroadcaster`: wraps outbound `IncidentAlertDto` in a cluster envelope `{"origin": "<instanceUuid>", "alert": ...}`, sends locally via `SimpMessagingTemplate`, publishes `SELECT pg_notify('safar_safety_alerts', ?)` on PostgreSQL, and runs a single daemon listener thread (`LISTEN safar_safety_alerts`) that forwards alerts from sibling replicas (`!origin.equals(instanceUuid)`) to local STOMP subscribers.

- [ ] **Step 1: Write `ClusterScalingSafetyTest.java` (RED)**

Asserts:
1. When `pg_try_advisory_xact_lock` returns `false` (another replica holds the lock), `PostgresClusterLocks.tryRunLocked` skips execution (`0` duplicate runs); when `true`, executes once.
2. Flooding `LoginRateLimitFilter` with `12,000` distinct spoofed IPs never lets `attemptsByIp` exceed `10,000` entries.
3. Receiving a remote `LISTEN/NOTIFY` payload with a different `origin` UUID forwards `IncidentAlertDto` to `SimpMessagingTemplate`, while a payload from the same `origin` UUID is ignored (no duplicate local echo).

- [ ] **Step 2: Run test to verify failure** → `cd backend; .\mvnw.cmd -o test -Dtest=ClusterScalingSafetyTest` FAILS.

- [ ] **Step 3: Implement `PostgresClusterLocks`, bounded `LoginRateLimitFilter` + DB counter, bounded `UserStatusCache`, locked schedulers, and `LISTEN/NOTIFY` `IncidentBroadcaster`**

- [ ] **Step 4: Run full backend test suite** → `cd backend; .\mvnw.cmd -o test` PASSES.

- [ ] **Step 5: Commit across owning blocks (`block/1-identity`, `block/4-incident`)**

```bash
git add backend/src/main/java/com/safar/common/PostgresClusterLocks.java backend/src/main/java/com/safar/auth/LoginRateLimitFilter.java backend/src/main/java/com/safar/auth/UserStatusCache.java backend/src/main/java/com/safar/touristid/ChainOutboxWorker.java backend/src/test/java/com/safar/common/ClusterScalingSafetyTest.java
git commit -m "perf(block1): add PostgreSQL advisory locks, DB rate limiting and bounded auth caches for multi-replica scaling"
git add backend/src/main/java/com/safar/incident/SignalLossScheduler.java backend/src/main/java/com/safar/incident/IncidentBroadcaster.java
git commit -m "feat(block4): add multi-replica advisory lock on SignalLossScheduler and LISTEN/NOTIFY STOMP alert relay"
```

---

### Task 16: Signed EIP-155 raw EVM transactions (`eth_sendRawTransaction`) for public & permissioned blockchains (B5) — fixes A15, R12

**Files:**
- Create: `backend/src/main/java/com/safar/blockchain/EvmRawTransactionSigner.java`
- Modify: `backend/src/main/java/com/safar/blockchain/EvmRpcBlockchainIdService.java`
- Modify: `backend/src/main/resources/application-chain.yml`, `.env.prod.example`
- Create: `backend/src/test/java/com/safar/blockchain/EvmRawTransactionSignerTest.java`

**Interfaces:**
- New optional env var: `BLOCKCHAIN_SIGNER_PRIVATE_KEY` (`safar.blockchain.signer-private-key`, default `""`).
- When `BLOCKCHAIN_SIGNER_PRIVATE_KEY` is non-blank (64 hex chars, optional `0x` prefix):
  - `EvmRawTransactionSigner.deriveAddress(privateKeyHex)` derives the checksummed/lowercase `0x` Ethereum sender address from secp256k1 `G * privKey` + Keccak-256 (last 20 bytes) using `org.bouncycastle:bcprov-jdk18on:1.80` (already in `pom.xml` — zero Jackson-2 `web3j` dependency!).
  - `EvmRpcBlockchainIdService` queries `eth_chainId`, `eth_getTransactionCount(sender, "pending")`, and `eth_gasPrice`, signs an EIP-155 raw transaction (`v = chainId * 2 + 35 + recId`, canonical low-`S` RLP), and submits `eth_sendRawTransaction` — working natively against **Polygon PoS, Polygon Amoy, Ethereum Sepolia, Base, Arbitrum, or Hyperledger Besu**!
- When `BLOCKCHAIN_SIGNER_PRIVATE_KEY` is blank: seamlessly uses `eth_sendTransaction` against private internal Anvil / local Hardhat.
- Also replaces deprecated Jackson 3 `JsonNode#asText()` in `EvmRpcBlockchainIdService.java` with `asString("")`.

- [ ] **Step 1: Write `EvmRawTransactionSignerTest.java` (RED)**

Tests:
1. Known Hardhat/Anvil Account #0 private key `0xac0974bec39a17e36ba4a6b4d238ff944bacb478cbed5efcae784d7bf4f2ff80` derives exact 42-char address `0xf39fd6e51aad88f6f4ce6ab8827279cfffb92266`! (Proves secp256k1 + Keccak-256 derivation & catches the earlier 39-char address typo mathematically!)
2. Signing a deterministic EIP-155 transaction (`chainId = 31337`, `nonce = 0`, `gasPrice = 1_000_000_000L`, `gasLimit = 300_000L`, `to = 0x5FbDB2315678afecb367f032d93F642f64180aa3`, `data = 0x1234`) produces valid `0x`-prefixed RLP hex with canonical low-`S` signature (`s <= secp256k1.n / 2`) and deterministic EIP-155 `v` (`62709` or `62710`).

- [ ] **Step 2: Run test to verify failure** → `cd backend; .\mvnw.cmd -o test -Dtest=EvmRawTransactionSignerTest` FAILS.

- [ ] **Step 3: Implement `EvmRawTransactionSigner.java` + wire into `EvmRpcBlockchainIdService.java` + add `BLOCKCHAIN_SIGNER_PRIVATE_KEY=` to `application-chain.yml` and `.env.prod.example`**

- [ ] **Step 4: Run tests & verify zero compiler warnings across all 190+ backend files**

Run: `cd backend; .\mvnw.cmd -o test`
Expected: ALL backend tests PASS and **zero** deprecation warnings from `javac`!

- [ ] **Step 5: Commit (`block/5-trust-ai`)**

```bash
git add backend/src/main/java/com/safar/blockchain/EvmRawTransactionSigner.java backend/src/main/java/com/safar/blockchain/EvmRpcBlockchainIdService.java backend/src/main/resources/application-chain.yml .env.prod.example backend/src/test/java/com/safar/blockchain/EvmRawTransactionSignerTest.java
git commit -m "feat(block5): add EIP-155 raw EVM transaction signing via BouncyCastle for public/permissioned chains"
```

---

## Execution Order and Merge Sequence

```mermaid
flowchart LR
  T1["T1 Hygiene + lockfiles"] --> T2["T2 Payment lockout P0"]
  T1 --> T3["T3 STOMP authz P0"]
  T2 --> T13["T13 Webhook payment.captured"]
  T2 --> T4["T4 prod profile + guard + seed move"]
  T3 --> T14["T14 HttpOnly cookie + logout revocation + 500 sanitizer"]
  T14 --> T15["T15 Multi-replica advisory locks + LISTEN/NOTIFY"]
  T4 --> T8["T8 40-hex EVM addresses"]
  T8 --> T16["T16 EIP-155 eth_sendRawTransaction"]
  T1 --> T5["T5 Same-origin web + tiles"]
  T5 --> T10["T10 Demo UI & checkout gating"]
  T15 --> T6["T6 Images + Caddy LB"]
  T10 --> T6
  T6 --> T7["T7 Prod compose"]
  T16 --> T7
  T7 --> T9["T9 CI/CD + GHCR"]
  T7 --> T12["T12 Staff + DB/Chain/Photo backups + runbook"]
  T1 --> T11["T11 Android Keystore + release hardening"]
```

Merge to `main` in dependency-clean order (`--no-ff`, then fast-forward all `block/*` branches to `main`):
1. **`block/2-operator`:** `T1` (web lockfile), `T13` (`markBookingConfirmedIfPending`), `T5` (same-origin client + proxy), `T10` (`VerifyTouristPage` + `PaymentCheckoutModal`), `T14` (web cookie client), `T6` (web Dockerfile/Caddyfile).
2. **`block/5-trust-ai`:** `T1` (contracts lockfile), `T2` (sandbox lockout), `T4` (move `R__seed_demo.sql` to `db/seed`), `T8` (40-hex EVM addresses), `T13` (`RazorpayWebhookService` `payment.captured`), `T16` (`EvmRawTransactionSigner`), `T11` (`BookingPaymentActivity`).
3. **`block/1-identity`:** `T1` (`.gitignore`), `T3` (STOMP `SUBROLE_POLICE`), `T4` (`application-prod.yml` + `ProductionConfigGuard`), `T14` (`V11`, `HttpOnly` cookie, `/logout`, `GlobalExceptionHandler`), `T15` (`PostgresClusterLocks`, DB rate limit, bounded caches, `ChainOutboxWorker`), `T6` (backend Dockerfile), `T7` (`docker-compose.prod.yml`), `T9` (CI/CD), `T10` (`LoginPage`), `T11` (`LoginActivity`), `T12` (ops scripts + `DEPLOYMENT.md`).
4. **`block/3-tracking`:** `T5` (`mapTiles.js` + `CabTripsPage`), `T10` (`CabTripsPage` `DEMO_MODE`), `T11` (Android Keystore `SessionManager`, `build.gradle`, `network_security_config.xml`).
5. **`block/4-incident`:** `T5` (`LiveCommandMapPage` tiles), `T10` (`LiveCommandMapPage` `DEMO_MODE`), `T15` (`SignalLossScheduler` lock + `IncidentBroadcaster` `LISTEN/NOTIFY`).

## Definition of Done (Zero-Shortcut Go-Live Checklist)

- [ ] `mvn test` (`0` failures, `0` compiler deprecation warnings), `node --test web/tests/*.test.mjs`, `vite build`, `hardhat compile`, both Docker builds: green in CI.
- [ ] `smoke-prod.sh <domain>` prints `smoke ok` (health UP, HSTS + CSP present, demo login `401`, OpenAPI hidden).
- [ ] Tourist/Booth/Operator accounts cannot subscribe to `/topic/safety/alerts` (Task 3 test).
- [ ] Forged `sandbox_sig_…` signature is rejected in `prod` (`503`/`400`, Task 2 test), and asynchronous `payment.captured` webhooks reconcile ledger + escrow + booking status idempotently (Task 13 test).
- [ ] Web login sets `HttpOnly; SameSite=Strict` cookie (`safar_access_token`), blocks missing `X-Requested-With` CSRF attempts (`403`), immediately revokes tokens on `POST /api/auth/logout`, and returns sanitized `500` JSON on unexpected exceptions (Task 14 test).
- [ ] Multi-replica `--scale backend=2` runs with zero duplicate scheduled jobs, bounded `10,000`-key memory caps, and cross-replica STOMP alert fan-out via PostgreSQL `LISTEN/NOTIFY` (Task 15 test).
- [ ] Blockchain registry supports both persistent internal Anvil and signed EIP-155 `eth_sendRawTransaction` to public/permissioned EVM chains (Task 8 + Task 16 tests).
- [ ] Nightly backup captures PostgreSQL `.dump`, `anvil-state.json`, and `/data/uploads` tourist KYC photos (`uploads-*.tar.gz`), with verified restore script (Task 12).
- [ ] Android release APK encrypts tokens via Android Keystore `AES/GCM/NoPadding`, removes all `Emily Watson` / `Safar@123` / offline Sandbox fallbacks, points to `https://<domain>/`, and rejects cleartext `http://` (Task 11).

## Self-Review

- **Spec coverage:** R1→T2, R2→T4, R3→T10, R4→T4, R5→T4, R6→T4, R7→T11, R8→T10, R9→T1, R10→T5, R11→T10/T11, R12→T13/T16; A1→T3, A2→T8, A3→T6/T7, A4→T5, A5→T6, A6→T4, A7→T1/T9, A8→T12, A9→T12, A10→T9, A11→T11, A12→T13, A13→T14, A14→T15, A15→T16. **Zero skipped subsystems or deferred code shortcuts remain.**
- **Placeholders:** none; every external go-live secret/domain/keystore input is parameterized cleanly in `.env.prod.example` and Gradle properties.
- **Type consistency:** `RazorpayPaymentGateway` 5-arg constructor consistent across T2 & tests; `BookingQueryService.markBookingConfirmedIfPending(UUID)` consistent across T13 Block 2 & Block 5; `V11__auth_revocation_and_ratelimit.sql` tables (`revoked_tokens`, `login_rate_limits`) consistent across T14 & T15; `EvmRawTransactionSigner` derives the exact 42-char `0xf39fd6e51aad88f6f4ce6ab8827279cfffb92266` address fixed in T8.
