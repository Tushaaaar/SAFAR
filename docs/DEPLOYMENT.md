# SAFAR v3.3 Production Deployment Runbook (AWS Amplify Free Tier + ₹0 Student Stack)

This runbook deploys **SAFAR v3.3** to production at **₹0 / $0 student cost** with zero security shortcuts:
- **Web Frontend:** **AWS Amplify Hosting (Free Tier)** auto-building `web/` from GitHub via root `amplify.yml` (with HSTS, strict CSP, `X-Frame-Options: DENY`, and `VITE_DEMO_MODE=false`).
- **Backend + PostGIS 18-3.6:** Non-root Java 25 Spring Boot (`prod,chain`) + multi-arch `imresamu/postgis:18-3.6-bookworm` behind Caddy 2 Auto-HTTPS (`docker-compose.prod.yml`) on an **AWS Free Tier EC2 Ubuntu 24.04 VM** (or GitHub Student Pack Azure $100 VM / Oracle Cloud Always-Free ARM VM; also supports **Supabase Free Tier PostGIS** via `DB_URL`).
- **Blockchain (`₹0 Free for Students`):** Supports **Ethereum Sepolia / Polygon Amoy** public student testnets via locally signed EIP-155 `eth_sendRawTransaction` (`EvmRawTransactionSigner`) **or** persistent self-hosted **Foundry Anvil** inside Docker.
- **Payments (`₹0 Free for Students`):** **Razorpay Test Mode (`rzp_test_*`)** with real Orders API, Checkout modal (`success@razorpay`), constant-time HMAC-SHA256 verification, idempotent `payment.captured` webhook reconciliation, and `safar.payment.sandbox-allowed=false` (forged `sandbox_sig_*` tokens permanently blocked).

---

## 1. Deploy the Web Frontend on AWS Amplify (Free Tier)

1. Open **AWS Console → AWS Amplify → Create new app → GitHub** and select `Tushaaaar/SAFAR` (`main` branch).
2. AWS Amplify automatically detects root [`amplify.yml`](../amplify.yml) (`appRoot: web`).
3. Under **Environment variables** in Amplify Console, set:
   - `VITE_USE_MOCKS` = `false`
   - `VITE_DEMO_MODE` = `false`
   - *(Choose one routing mode)*:
     - **Same-Origin Proxy (Recommended — enables `SameSite=Strict` `HttpOnly` cookies):** Leave `VITE_API_BASE_URL` empty, set `VITE_WS_URL=wss://<your-backend-domain>/ws`, and in **Amplify → Hosting → Rewrites and redirects** add:
       1. Source: `/api/<*>` → Target: `https://<your-backend-domain>/api/<*>` → Type: `200 (Rewrite)`
       2. Source: `/<*>` → Target: `/index.html` → Type: `200 (Rewrite)` *(place after static file rules or use Amplify's default SPA rule `</^[^.]+$|\.(?!(css|gif|ico|jpg|js|png|txt|svg|woff|woff2|ttf|map|json|webp)$)([^.]+$)/>` → `/index.html` `200`)*.
     - **Direct Cross-Origin Mode:** Set `VITE_API_BASE_URL=https://<your-backend-domain>` and `VITE_WS_URL=wss://<your-backend-domain>/ws`.
4. Save and deploy. Copy your Amplify HTTPS URL (e.g., `https://main.<app-id>.amplifyapp.com`).

---

## 2. Provision the Free Student Backend + PostGIS Host

1. Launch an **Ubuntu 24.04 LTS** VM (AWS Free Tier `t3.micro`/`t4g.small`, Azure for Students, or Oracle Always Free ARM).
2. **Security Group / Firewall:** Allow **TCP `22`** (your IP), **TCP `80`**, and **TCP+UDP `443`**. Keep `5432`, `8080`, and `8545` closed externally.
3. Point a free DNS `A` record (e.g., DuckDNS / Cloudflare / GitHub Student Pack Namecheap domain, e.g. `api.safar.<domain>`) to the VM's public IP so Caddy provisions Let's Encrypt TLS automatically.
4. Install Docker Engine + Compose plugin on the VM and prepare `/opt/safar`:
   ```bash
   curl -fsSL https://get.docker.com | sudo sh
   sudo usermod -aG docker $USER
   sudo mkdir -p /opt/safar && sudo chown $USER:$USER /opt/safar
   ```

---

## 3. Generate Production Secrets (`.env.prod`)

Copy `.env.prod.example` to `/opt/safar/.env.prod`, lock permissions (`chmod 600 /opt/safar/.env.prod`), and generate 48-byte random values for every secret:

```bash
openssl rand -base64 48
```

- Set `SAFAR_CORS_ORIGIN_PATTERNS=https://main.<app-id>.amplifyapp.com,https://api.safar.<domain>` (exact `https://` origins, **zero wildcards** — `ProductionConfigGuard` refuses to boot with `*` or `http://`).
- Set `RAZORPAY_KEY_ID=rzp_test_...`, `RAZORPAY_KEY_SECRET=...`, and `RAZORPAY_WEBHOOK_SECRET=<openssl-rand-output>`.
- **Seal an offline backup** of `DOC_AES_KEY` and `DOC_BLIND_INDEX_SECRET` (losing them makes encrypted KYC identity numbers unrecoverable).

### Blockchain Option (`₹0` Student Choice)
- **Option A — Zero-Faucet Persistent Foundry Anvil (Default):** Leave `BLOCKCHAIN_RPC_URL=http://anvil:8545` and `BLOCKCHAIN_SIGNER_PRIVATE_KEY=` empty.
- **Option B — Public Ethereum Sepolia or Polygon Amoy Testnet (`₹0` Explorer-Verifiable):**
  1. Create a free Alchemy/Infura Sepolia (`chainId 11155111`) or Polygon Amoy (`chainId 80002`) RPC URL and claim free testnet gas from Google Cloud Web3 Faucet or Alchemy Faucet.
  2. Set `BLOCKCHAIN_RPC_URL`, `BLOCKCHAIN_CONTRACT_ADDRESS`, and `BLOCKCHAIN_SIGNER_PRIVATE_KEY` in `/opt/safar/.env.prod`. `EvmRawTransactionSigner` signs EIP-155 raw transactions locally via BouncyCastle secp256k1 (`eth_sendRawTransaction`).

---

## 4. Automated GitHub Actions Publish & Deploy

1. Every push to `main` runs [`.github/workflows/ci.yml`](../.github/workflows/ci.yml) (`55+` JUnit/PostGIS tests, Node Gate G2/G3/Production tests, Vite prod build, Hardhat compile, and both Docker builds) and publishes `ghcr.io/tushaaaar/safar-backend:<sha>` & `safar-web:<sha>` via [`release.yml`](../.github/workflows/release.yml).
2. Add repository secrets `DEPLOY_HOST`, `DEPLOY_USER`, and `DEPLOY_SSH_KEY` in GitHub → **Settings → Environments → `production`**.
3. Run **Actions → SAFAR Deploy** with the target commit SHA (or `main`). The workflow pulls the images, restarts the stack, and runs `scripts/smoke-prod.sh`.

---

## 5. First-Time Staff Provisioning & Razorpay Webhook Wiring

Because `R__seed_demo.sql` (`Safar@123`) is completely excluded from `prod`, create real officer and operator accounts via [`scripts/create-staff-user.sql`](../scripts/create-staff-user.sql):

```bash
cd /opt/safar
# Create Police Command officer
docker compose -f docker-compose.prod.yml --env-file .env.prod exec -T postgres \
  psql -U safar -d safar \
  -v username=police.shillong -v password='<StrongPassphrase>' -v role=SAFETY -v sub_role=POLICE \
  -v org_name='' -v org_category='' -v org_city='' -v org_gstin='' < scripts/create-staff-user.sql

# Create Booth Issuance officer
docker compose -f docker-compose.prod.yml --env-file .env.prod exec -T postgres \
  psql -U safar -d safar \
  -v username=booth.guwahati -v password='<StrongPassphrase>' -v role=SAFETY -v sub_role=BOOTH \
  -v org_name='' -v org_category='' -v org_city='' -v org_gstin='' < scripts/create-staff-user.sql

# Create Verified Homestay Operator
docker compose -f docker-compose.prod.yml --env-file .env.prod exec -T postgres \
  psql -U safar -d safar \
  -v username=hotel.pinewood -v password='<StrongPassphrase>' -v role=OPERATOR -v sub_role=HOTEL \
  -v org_name='Pinewood Heritage Homestay' -v org_category=HOTEL -v org_city=Shillong -v org_gstin='17AABCP1234H1Z5' < scripts/create-staff-user.sql
```

In **Razorpay Dashboard (Test Mode) → Settings → Webhooks**, add:
- **Webhook URL:** `https://<your-backend-domain>/api/payments/razorpay/webhook`
- **Secret:** Your `RAZORPAY_WEBHOOK_SECRET`
- **Active Events:** `payment.captured`, `payment.failed`, `refund.processed`

---

## 6. Backups, Horizontal Scaling & Rollback

- **Automated Nightly Backup (PostgreSQL + Anvil Ledger + `/data/uploads` KYC Photos):**
  ```cron
  15 2 * * * /opt/safar/scripts/backup-db.sh >> /var/log/safar-backup.log 2>&1
  ```
- **Disaster-Recovery Restore:**
  ```bash
  sh /opt/safar/scripts/restore-db.sh backups/safar-<STAMP>.dump backups/uploads-<STAMP>.tar.gz
  ```
- **Multi-Replica Horizontal Scaling (`--scale backend=2`):**
  ```bash
  docker compose -f docker-compose.prod.yml --env-file .env.prod up -d --scale backend=2
  ```
  *(Safe across multiple replicas via PostgreSQL `pg_try_advisory_xact_lock`, `LISTEN/NOTIFY` STOMP relay, `revoked_tokens`, and `login_rate_limits`.)*
- **Rollback:** Trigger **Actions → SAFAR Deploy** with the previous green commit SHA.

---

## 7. Signed Android Release APK

1. Generate a release keystore (`keytool -genkeypair -v -keystore android/safar-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias safar`) and create un-committed `android/keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`).
2. Build the hardened HTTPS-only, AndroidKeyStore-encrypted release APK pointing to your backend domain:
   ```bash
   cd android
   ./gradlew assembleRelease -PsafarApiBaseUrl=https://<your-backend-domain>/
   ```
