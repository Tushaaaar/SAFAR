import React, { Suspense, useState } from 'react';
import { BrowserRouter, Navigate, Route, Routes, useNavigate } from 'react-router-dom';
import { AuthProvider, getHomeRouteForRole, useAuth } from './auth/AuthContext';
import ProtectedRoute from './auth/ProtectedRoute';
import Navbar from './components/Navbar';

const pageModules = import.meta.glob('./pages/**/*.jsx');

function DefaultLoginFallback() {
  const { login, isAuthenticated, user } = useAuth();
  const navigate = useNavigate();
  const [username, setUsername] = useState('hotel1');
  const [password, setPassword] = useState('Safar@123');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  if (isAuthenticated && user) {
    return <Navigate to={getHomeRouteForRole(user.role)} replace />;
  }

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const loggedIn = await login(username, password);
      navigate(getHomeRouteForRole(loggedIn.role), { replace: true });
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Login failed');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="page-shell" style={{ maxWidth: 460, marginTop: '3.5rem' }}>
      <div className="card">
        <h2 style={{ marginTop: 0 }}>SAFAR v3.3 Sign In</h2>
        <p style={{ color: 'var(--muted)', fontSize: '0.9rem' }}>
          Zero-PII Tourist Safety &amp; Verified Commission Platform
        </p>
        <form onSubmit={handleSubmit} style={{ display: 'grid', gap: '0.9rem' }}>
          <div>
            <label className="label" htmlFor="safar-user">Username</label>
            <input id="safar-user" className="input" value={username} onChange={(e) => setUsername(e.target.value)} required />
          </div>
          <div>
            <label className="label" htmlFor="safar-pass">Password</label>
            <input id="safar-pass" type="password" className="input" value={password} onChange={(e) => setPassword(e.target.value)} required />
          </div>
          {error && <div className="badge badge-danger" style={{ padding: '0.5rem 0.75rem' }}>{error}</div>}
          <button type="submit" className="btn" disabled={submitting}>
            {submitting ? 'Signing in...' : 'Sign In'}
          </button>
        </form>
      </div>
    </div>
  );
}

function RouteSlotPlaceholder({ title, ownerBlock, routePath }) {
  return (
    <div className="page-shell">
      <div className="card">
        <h2 style={{ marginTop: 0 }}>{title}</h2>
        <p style={{ color: 'var(--muted)' }}>
          Route <code>{routePath}</code> is registered and role-protected ({ownerBlock}).
        </p>
      </div>
    </div>
  );
}

function resolvePage(globPath, FallbackComponent) {
  const loader = pageModules[globPath];
  return loader ? React.lazy(loader) : FallbackComponent;
}

const LoginView = resolvePage('./pages/LoginPage.jsx', DefaultLoginFallback);
const TouristExploreView = resolvePage(
  './pages/tourist/TouristExplorePage.jsx',
  () => <RouteSlotPlaceholder title="Explore SAFAR-Verified Marketplace" ownerBlock="Block 2" routePath="/tourist/explore" />
);
const VerifyTouristView = resolvePage(
  './pages/operator/VerifyTouristPage.jsx',
  () => <RouteSlotPlaceholder title="Operator Zero-PII QR Verification" ownerBlock="Block 2" routePath="/operator/verify" />
);
const Form3View = resolvePage(
  './pages/operator/Form3Page.jsx',
  () => <RouteSlotPlaceholder title="Statutory Foreign Guest Form III" ownerBlock="Block 2" routePath="/operator/form3/:code" />
);
const OperatorListingsView = resolvePage(
  './pages/operator/OperatorListingsPage.jsx',
  () => <RouteSlotPlaceholder title="Operator Verified Listings" ownerBlock="Block 2" routePath="/operator/listings" />
);
const CabTripsView = resolvePage(
  './pages/operator/CabTripsPage.jsx',
  () => <RouteSlotPlaceholder title="Cab Route Assignment & Telemetry" ownerBlock="Block 3" routePath="/operator/trips" />
);
const OperatorPayoutsView = resolvePage(
  './pages/operator/OperatorPayoutsPage.jsx',
  () => <RouteSlotPlaceholder title="Operator Escrow Settlements & Payouts" ownerBlock="Block 5" routePath="/operator/payouts" />
);
const BoothIssueView = resolvePage(
  './pages/safety/BoothIssuePage.jsx',
  () => <RouteSlotPlaceholder title="Tourism Booth Digital ID Issuance" ownerBlock="Block 1" routePath="/safety/booth" />
);
const LiveCommandMapView = resolvePage(
  './pages/safety/LiveCommandMapPage.jsx',
  () => <RouteSlotPlaceholder title="Safety Live STOMP Command Map" ownerBlock="Block 4" routePath="/safety/map" />
);
const IncidentsLogView = resolvePage(
  './pages/safety/IncidentsLogPage.jsx',
  () => <RouteSlotPlaceholder title="Safety Incidents & Risk Zones" ownerBlock="Block 4" routePath="/safety/incidents" />
);
const AuditAnalyticsView = resolvePage(
  './pages/safety/AuditAnalyticsPage.jsx',
  () => <RouteSlotPlaceholder title="Blockchain Tamper Audit & AI Safety Score" ownerBlock="Block 5" routePath="/safety/audit" />
);
const RevenueDashboardView = resolvePage(
  './pages/safety/RevenueDashboardPage.jsx',
  () => <RouteSlotPlaceholder title="SAFAR Commission & Double-Entry Ledger" ownerBlock="Block 5" routePath="/safety/revenue" />
);

function RootRedirect() {
  const { isAuthenticated, user } = useAuth();
  if (!isAuthenticated || !user) {
    return <Navigate to="/login" replace />;
  }
  return <Navigate to={getHomeRouteForRole(user.role)} replace />;
}

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Navbar />
        <Suspense fallback={<div className="page-shell"><div className="card">Loading SAFAR view...</div></div>}>
          <Routes>
            <Route path="/" element={<RootRedirect />} />
            <Route path="/login" element={<LoginView />} />

            {/* Tourist Portal */}
            <Route
              path="/tourist/explore"
              element={
                <ProtectedRoute allowedRoles={['TOURIST']}>
                  <TouristExploreView />
                </ProtectedRoute>
              }
            />

            {/* Operator Portal */}
            <Route
              path="/operator/verify"
              element={
                <ProtectedRoute allowedRoles={['OPERATOR']}>
                  <VerifyTouristView />
                </ProtectedRoute>
              }
            />
            <Route
              path="/operator/form3/:code"
              element={
                <ProtectedRoute allowedRoles={['OPERATOR']}>
                  <Form3View />
                </ProtectedRoute>
              }
            />
            <Route
              path="/operator/listings"
              element={
                <ProtectedRoute allowedRoles={['OPERATOR']}>
                  <OperatorListingsView />
                </ProtectedRoute>
              }
            />
            <Route
              path="/operator/trips"
              element={
                <ProtectedRoute allowedRoles={['OPERATOR']}>
                  <CabTripsView />
                </ProtectedRoute>
              }
            />
            <Route
              path="/operator/payouts"
              element={
                <ProtectedRoute allowedRoles={['OPERATOR']}>
                  <OperatorPayoutsView />
                </ProtectedRoute>
              }
            />

            {/* Safety & Revenue Command Portal */}
            <Route
              path="/safety/booth"
              element={
                <ProtectedRoute allowedRoles={['SAFETY']}>
                  <BoothIssueView />
                </ProtectedRoute>
              }
            />
            <Route
              path="/safety/map"
              element={
                <ProtectedRoute allowedRoles={['SAFETY']}>
                  <LiveCommandMapView />
                </ProtectedRoute>
              }
            />
            <Route
              path="/safety/incidents"
              element={
                <ProtectedRoute allowedRoles={['SAFETY']}>
                  <IncidentsLogView />
                </ProtectedRoute>
              }
            />
            <Route
              path="/safety/audit"
              element={
                <ProtectedRoute allowedRoles={['SAFETY']}>
                  <AuditAnalyticsView />
                </ProtectedRoute>
              }
            />
            <Route
              path="/safety/revenue"
              element={
                <ProtectedRoute allowedRoles={['SAFETY']}>
                  <RevenueDashboardView />
                </ProtectedRoute>
              }
            />

            <Route path="*" element={<RootRedirect />} />
          </Routes>
        </Suspense>
      </BrowserRouter>
    </AuthProvider>
  );
}
