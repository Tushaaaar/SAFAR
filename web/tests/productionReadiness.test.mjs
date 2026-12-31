import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const read = (rel) => fs.readFileSync(path.resolve(__dirname, '..', rel), 'utf8');

test('web client is same-origin/Amplify-ready (no hardcoded :8080), sends HttpOnly cookies + CSRF header, and revokes on logout', () => {
  const axiosSrc = read('src/api/axiosClient.js');
  const wsSrc = read('src/api/wsClient.js');
  const authSrc = read('src/auth/AuthContext.jsx');
  const viteSrc = read('vite.config.js');

  assert.doesNotMatch(axiosSrc, /:8080/);
  assert.doesNotMatch(wsSrc, /:8080/);
  assert.match(axiosSrc, /withCredentials:\s*true/);
  assert.match(axiosSrc, /'X-Requested-With':\s*'SAFAR-Web'/);
  assert.match(authSrc, /\/api\/auth\/logout/);
  assert.match(viteSrc, /'\/api'/);
  assert.match(viteSrc, /'\/ws'/);
});

test('map tiles come from one env-configurable module', () => {
  const tilesSrc = read('src/utils/mapTiles.js');
  assert.match(tilesSrc, /VITE_TILE_URL/);

  for (const page of ['src/pages/operator/CabTripsPage.jsx', 'src/pages/safety/LiveCommandMapPage.jsx']) {
    const src = read(page);
    assert.doesNotMatch(src, /tile\.openstreetmap\.org/, page);
    assert.match(src, /TILE_URL/, page);
  }
});

test('demo credentials, demo actions, and offline sandbox checkout are gated by DEMO_MODE', () => {
  assert.match(read('src/utils/appMode.js'), /VITE_DEMO_MODE/);

  const login = read('src/pages/LoginPage.jsx');
  assert.match(login, /DEMO_MODE \? 'Safar@123' : ''/);
  assert.match(login, /\{DEMO_MODE && \(/);

  for (const page of [
    'src/pages/operator/VerifyTouristPage.jsx',
    'src/pages/operator/CabTripsPage.jsx',
    'src/pages/safety/LiveCommandMapPage.jsx',
    'src/components/PaymentCheckoutModal.jsx',
  ]) {
    assert.match(read(page), /DEMO_MODE/, page);
  }
});

test('production deployment artifacts exist (AWS Amplify, Dockerfiles, Caddyfile, prod compose, CI/CD, backups, runbook)', () => {
  const readRoot = (rel) => fs.readFileSync(path.resolve(__dirname, '../..', rel), 'utf8');

  const amplify = readRoot('amplify.yml');
  assert.match(amplify, /appRoot:\s*web/);
  assert.match(amplify, /VITE_DEMO_MODE=false/);
  assert.match(amplify, /Strict-Transport-Security/);

  const backendDocker = readRoot('backend/Dockerfile');
  assert.match(backendDocker, /eclipse-temurin:25-jre/);
  assert.match(backendDocker, /USER safar/);

  const caddy = readRoot('web/Caddyfile');
  assert.match(caddy, /health_uri \/actuator\/health\/readiness/);
  assert.match(caddy, /Content-Security-Policy/);

  const prodCompose = readRoot('docker-compose.prod.yml');
  assert.match(prodCompose, /imresamu\/postgis:18-3\.6-bookworm/);
  assert.match(prodCompose, /SPRING_PROFILES_ACTIVE:\s*prod,chain/);

  assert.match(readRoot('.github/workflows/ci.yml'), /npm ci/);
  assert.match(readRoot('.github/workflows/release.yml'), /ghcr\.io/);
  assert.match(readRoot('.github/workflows/deploy.yml'), /smoke-prod\.sh/);
  assert.match(readRoot('.github/dependabot.yml'), /package-ecosystem:\s*maven/);

  assert.match(readRoot('scripts/create-staff-user.sql'), /gen_salt\('bf'/);
  assert.match(readRoot('scripts/backup-db.sh'), /uploads-\$STAMP\.tar\.gz/);
  assert.match(readRoot('scripts/restore-db.sh'), /pg_restore/);
  assert.match(readRoot('scripts/smoke-prod.sh'), /strict-transport-security/);
  assert.match(readRoot('docs/DEPLOYMENT.md'), /AWS Amplify/);
});
