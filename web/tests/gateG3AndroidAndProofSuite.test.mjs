import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const repoRoot = path.resolve(__dirname, '../..');
const androidMain = path.join(repoRoot, 'android/app/src/main');
const javaRoot = path.join(androidMain, 'java/com/safar');

const REQUIRED_ANDROID_CLASSES = [
  { rel: 'net/SessionManager.java', pkg: 'com.safar.net', cls: 'SessionManager' },
  { rel: 'net/SafarApiService.java', pkg: 'com.safar.net', cls: 'SafarApiService' },
  { rel: 'net/ApiClient.java', pkg: 'com.safar.net', cls: 'ApiClient' },
  { rel: 'storage/OfflinePingEntity.java', pkg: 'com.safar.storage', cls: 'OfflinePingEntity' },
  { rel: 'storage/OfflinePingDao.java', pkg: 'com.safar.storage', cls: 'OfflinePingDao' },
  { rel: 'storage/AppDatabase.java', pkg: 'com.safar.storage', cls: 'AppDatabase' },
  { rel: 'storage/OfflinePingQueue.java', pkg: 'com.safar.storage', cls: 'OfflinePingQueue' },
  { rel: 'service/LocationTrackingService.java', pkg: 'com.safar.service', cls: 'LocationTrackingService' },
  { rel: 'ui/MainNavActivity.java', pkg: 'com.safar.ui', cls: 'MainNavActivity' },
  { rel: 'ui/LoginActivity.java', pkg: 'com.safar.ui', cls: 'LoginActivity' },
  { rel: 'ui/DigitalIdFragment.java', pkg: 'com.safar.ui', cls: 'DigitalIdFragment' },
  { rel: 'ui/CheckInOtpFragment.java', pkg: 'com.safar.ui', cls: 'CheckInOtpFragment' },
  { rel: 'ui/TouristBookingsFragment.java', pkg: 'com.safar.ui', cls: 'TouristBookingsFragment' },
  { rel: 'ui/TripTrackingFragment.java', pkg: 'com.safar.ui', cls: 'TripTrackingFragment' },
  { rel: 'ui/SosBottomSheet.java', pkg: 'com.safar.ui', cls: 'SosBottomSheet' },
  { rel: 'ui/PinSettingsFragment.java', pkg: 'com.safar.ui', cls: 'PinSettingsFragment' },
  { rel: 'ui/AlertsFragment.java', pkg: 'com.safar.ui', cls: 'AlertsFragment' },
  { rel: 'ui/BookingPaymentActivity.java', pkg: 'com.safar.ui', cls: 'BookingPaymentActivity' },
  { rel: 'ui/SafetyTrustCard.java', pkg: 'com.safar.ui', cls: 'SafetyTrustCard' },
];

test('all 19 Android Java classes exist with valid package, public type declaration, and balanced braces', () => {
  for (const item of REQUIRED_ANDROID_CLASSES) {
    const full = path.join(javaRoot, item.rel);
    assert.ok(fs.existsSync(full), `Missing Android Java file: ${item.rel}`);
    const src = fs.readFileSync(full, 'utf8');
    assert.match(src, new RegExp(`package\\s+${item.pkg.replace(/\./g, '\\.')}\\s*;`), `Wrong package in ${item.rel}`);
    assert.match(src, new RegExp(`public\\s+(?:abstract\\s+|final\\s+)?(class|interface)\\s+${item.cls}\\b`), `Missing public type ${item.cls}`);

    let depth = 0;
    for (const ch of src) {
      if (ch === '{') depth++;
      if (ch === '}') depth--;
      assert.ok(depth >= 0, `Unbalanced closing brace in ${item.rel}`);
    }
    assert.equal(depth, 0, `Unbalanced braces in ${item.rel}`);
  }
});

test('Android SDK 36, Gradle 8.11.1, ServiceCompat location guard, osmdroid user-agent, and Razorpay listener rules hold', () => {
  const wrapper = fs.readFileSync(path.join(repoRoot, 'android/gradle/wrapper/gradle-wrapper.properties'), 'utf8');
  assert.match(wrapper, /gradle-8\.11\.1-bin\.zip/);

  const manifest = fs.readFileSync(path.join(androidMain, 'AndroidManifest.xml'), 'utf8');
  assert.match(manifest, /android:scheme="upi"/);
  assert.match(manifest, /\.ui\.LoginActivity/);
  assert.match(manifest, /\.ui\.BookingPaymentActivity/);
  assert.match(manifest, /\.service\.LocationTrackingService/);
  assert.match(manifest, /android:foregroundServiceType="location"/);

  const locSvc = fs.readFileSync(path.join(javaRoot, 'service/LocationTrackingService.java'), 'utf8');
  const permIdx = locSvc.indexOf('ACCESS_FINE_LOCATION');
  const fgIdx = locSvc.indexOf('ServiceCompat.startForeground');
  assert.ok(permIdx > 0 && fgIdx > permIdx, 'LocationTrackingService must check ACCESS_FINE_LOCATION before ServiceCompat.startForeground');
  assert.match(locSvc, /FOREGROUND_SERVICE_TYPE_LOCATION/);

  const tripFrag = fs.readFileSync(path.join(javaRoot, 'ui/TripTrackingFragment.java'), 'utf8');
  const uaIdx = tripFrag.indexOf('setUserAgentValue');
  const mapIdx = tripFrag.indexOf('new MapView');
  assert.ok(uaIdx > 0 && mapIdx > uaIdx, 'TripTrackingFragment must call setUserAgentValue before creating MapView');

  const payAct = fs.readFileSync(path.join(javaRoot, 'ui/BookingPaymentActivity.java'), 'utf8');
  assert.match(payAct, /implements\s+PaymentResultWithDataListener/);
  assert.match(payAct, /sandbox_sig_/);
});

test('Gate G3 P1-P16 proof runner, tamper toggle script, test-plan.md, and PROOF_REPORT.md exist and cover P1..P16', () => {
  const proofScript = path.join(repoRoot, 'scripts/run-proof-suite.ps1');
  const tamperScript = path.join(repoRoot, 'scripts/demo-tamper-toggle.ps1');
  const testPlan = path.join(repoRoot, 'docs/test-plan.md');
  const proofReport = path.join(repoRoot, 'docs/PROOF_REPORT.md');

  for (const p of [proofScript, tamperScript, testPlan, proofReport]) {
    assert.ok(fs.existsSync(p), `Missing Gate G3 artifact: ${path.relative(repoRoot, p)}`);
  }

  const reportText = fs.readFileSync(proofReport, 'utf8');
  for (let i = 1; i <= 16; i++) {
    assert.match(reportText, new RegExp(`\\bP${i}\\b`), `PROOF_REPORT.md missing P${i}`);
  }
  assert.match(reportText, /PASS/);
});

test('Android release blocks cleartext, encrypts tokens with AndroidKeyStore AES-GCM, and gates demo fallbacks by BuildConfig.DEBUG', () => {
  const mainNetCfg = fs.readFileSync(path.join(androidMain, 'res/xml/network_security_config.xml'), 'utf8');
  assert.match(mainNetCfg, /cleartextTrafficPermitted="false"/);

  const debugNetCfg = fs.readFileSync(path.join(repoRoot, 'android/app/src/debug/res/xml/network_security_config.xml'), 'utf8');
  assert.match(debugNetCfg, /cleartextTrafficPermitted="true"/);

  const appGradle = fs.readFileSync(path.join(repoRoot, 'android/app/build.gradle'), 'utf8');
  assert.match(appGradle, /buildConfigField\s+"String",\s*"API_BASE_URL"/);
  assert.match(appGradle, /signingConfigs/);

  const sessionMgr = fs.readFileSync(path.join(javaRoot, 'net/SessionManager.java'), 'utf8');
  assert.match(sessionMgr, /BuildConfig\.API_BASE_URL/);
  assert.match(sessionMgr, /AndroidKeyStore/);
  assert.match(sessionMgr, /AES\/GCM\/NoPadding/);
  assert.match(sessionMgr, /BuildConfig\.DEBUG\s*\?\s*"Emily Watson"\s*:\s*""/);

  const loginAct = fs.readFileSync(path.join(javaRoot, 'ui/LoginActivity.java'), 'utf8');
  assert.match(loginAct, /BuildConfig\.DEBUG/);

  const payAct = fs.readFileSync(path.join(javaRoot, 'ui/BookingPaymentActivity.java'), 'utf8');
  assert.match(payAct, /BuildConfig\.DEBUG/);
});
