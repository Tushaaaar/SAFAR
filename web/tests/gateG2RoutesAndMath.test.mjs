import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const webSrc = path.resolve(__dirname, '../src');

const REQUIRED_12_PAGES = [
  'pages/LoginPage.jsx',
  'pages/safety/BoothIssuePage.jsx',
  'pages/operator/VerifyTouristPage.jsx',
  'pages/operator/Form3Page.jsx',
  'pages/operator/OperatorListingsPage.jsx',
  'pages/tourist/TouristExplorePage.jsx',
  'pages/operator/CabTripsPage.jsx',
  'pages/safety/LiveCommandMapPage.jsx',
  'pages/safety/IncidentsLogPage.jsx',
  'pages/safety/AuditAnalyticsPage.jsx',
  'pages/safety/RevenueDashboardPage.jsx',
  'pages/operator/OperatorPayoutsPage.jsx',
];

const REQUIRED_COMPONENTS = [
  'components/PaymentCheckoutModal.jsx',
  'components/QrCameraScanner.jsx',
  'components/ToastHost.jsx',
  'components/RouteLayer.jsx',
  'components/RiskZoneLayer.jsx',
  'components/IncidentDrawer.jsx',
  'components/BlockchainBadge.jsx',
  'components/SafetyScoreWidget.jsx',
];

test('all 12 Gate G2 web pages and 8 shared studio components exist and are non-stub implementations', () => {
  for (const rel of [...REQUIRED_12_PAGES, ...REQUIRED_COMPONENTS]) {
    const full = path.join(webSrc, rel);
    assert.ok(fs.existsSync(full), `Missing required Gate G2 file: ${rel}`);
    const lines = fs.readFileSync(full, 'utf8').trim().split(/\r?\n/).length;
    assert.ok(lines >= 35, `Expected ${rel} to be a real implementation (>=35 lines), found ${lines} lines`);
  }
});

test('money formatting, sandbox payment proof token, revenue projection math, and 6-persona routing are exact', async () => {
  const mod = await import('../src/utils/moneyAndProjection.js');
  const personaMod = await import('../src/utils/personaWorkspaces.js');

  assert.equal(mod.formatInrFromPaise(400_000), '₹4,000.00');
  assert.equal(mod.formatInrFromPaise(170_680), '₹1,706.80');
  assert.equal(mod.formatInrFromPaise(0), '₹0.00');

  const proof = mod.buildSandboxPaymentProof('order_sandbox_abc123', 'pay_sandbox_xyz789');
  assert.equal(proof.gatewayOrderId, 'order_sandbox_abc123');
  assert.equal(proof.gatewayPaymentId, 'pay_sandbox_xyz789');
  assert.equal(proof.gatewaySignature, 'sandbox_sig_order_sandbox_abc123_pay_sandbox_xyz789');

  const proj = mod.computeRevenueProjection({
    monthlyTourists: 10_000,
    avgSpendInr: 4_000,
    avgCommissionPct: 12,
  });
  assert.equal(proj.monthlyGmvInr, 40_000_000);
  assert.equal(proj.monthlySafarCommissionInr, 4_800_000);
  assert.equal(proj.annualSafarCommissionInr, 57_600_000);
  assert.equal(proj.monthlyGstInr, 864_000);
  assert.equal(proj.monthlyTcsInr, 200_000);
  assert.equal(proj.monthlyOperatorNetInr, 34_136_000);

  // 6 distinct persona home routes & route authorization checks
  assert.equal(personaMod.resolveHomeRouteForUser({ role: 'TOURIST', subRole: null }), '/tourist/explore');
  assert.equal(personaMod.resolveHomeRouteForUser({ role: 'SAFETY', subRole: 'BOOTH' }), '/safety/booth');
  assert.equal(personaMod.resolveHomeRouteForUser({ role: 'SAFETY', subRole: 'POLICE' }), '/safety/map');
  assert.equal(personaMod.resolveHomeRouteForUser({ role: 'OPERATOR', subRole: 'HOTEL' }), '/operator/verify');
  assert.equal(personaMod.resolveHomeRouteForUser({ role: 'OPERATOR', subRole: 'CAB' }), '/operator/trips');
  assert.equal(personaMod.resolveHomeRouteForUser({ role: 'OPERATOR', subRole: 'BIKE' }), '/operator/verify');

  assert.equal(personaMod.isPersonaAllowedOnRoute({ role: 'SAFETY', subRole: 'BOOTH' }, '/safety/revenue'), false);
  assert.equal(personaMod.isPersonaAllowedOnRoute({ role: 'SAFETY', subRole: 'POLICE' }, '/safety/booth'), false);
  assert.equal(personaMod.isPersonaAllowedOnRoute({ role: 'OPERATOR', subRole: 'HOTEL' }, '/operator/trips'), false);
  assert.equal(personaMod.isPersonaAllowedOnRoute({ role: 'OPERATOR', subRole: 'CAB' }, '/operator/form3/SAFAR-2026-0001'), false);
  assert.equal(personaMod.isPersonaAllowedOnRoute({ role: 'OPERATOR', subRole: 'BIKE' }, '/operator/trips'), false);
});

test('key proof & studio workspace surfaces exist (data-workspace tokens, html5-qrcode webcam, QR SVG, Coercion Script, Printable Invoice, Blockchain Badge)', () => {
  const css = fs.readFileSync(path.join(webSrc, 'styles.css'), 'utf8');
  assert.match(css, /data-workspace="POLICE"/);
  assert.match(css, /data-workspace="TOURIST"/);

  const scanner = fs.readFileSync(path.join(webSrc, 'components/QrCameraScanner.jsx'), 'utf8');
  assert.match(scanner, /Html5Qrcode/);

  const booth = fs.readFileSync(path.join(webSrc, 'pages/safety/BoothIssuePage.jsx'), 'utf8');
  assert.match(booth, /QRCodeSVG/);

  const drawer = fs.readFileSync(path.join(webSrc, 'components/IncidentDrawer.jsx'), 'utf8');
  assert.match(drawer, /coercionScriptWarning/);

  const revenue = fs.readFileSync(path.join(webSrc, 'pages/safety/RevenueDashboardPage.jsx'), 'utf8');
  assert.match(revenue, /window\.print/);
  assert.match(revenue, /computeRevenueProjection/);

  const audit = fs.readFileSync(path.join(webSrc, 'pages/safety/AuditAnalyticsPage.jsx'), 'utf8');
  assert.match(audit, /BlockchainBadge/);
  assert.match(audit, /SafetyScoreWidget/);
});
