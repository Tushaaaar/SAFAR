import React, { Suspense } from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from './auth/AuthContext';
import ProtectedRoute from './auth/ProtectedRoute';
import Navbar from './components/Navbar';
import ToastHost from './components/ToastHost';
import { resolveHomeRouteForUser } from './utils/personaWorkspaces';

const LoginPage = React.lazy(() => import('./pages/LoginPage'));
const TouristExplorePage = React.lazy(() => import('./pages/tourist/TouristExplorePage'));
const VerifyTouristPage = React.lazy(() => import('./pages/operator/VerifyTouristPage'));
const Form3Page = React.lazy(() => import('./pages/operator/Form3Page'));
const OperatorListingsPage = React.lazy(() => import('./pages/operator/OperatorListingsPage'));
const CabTripsPage = React.lazy(() => import('./pages/operator/CabTripsPage'));
const OperatorPayoutsPage = React.lazy(() => import('./pages/operator/OperatorPayoutsPage'));
const BoothIssuePage = React.lazy(() => import('./pages/safety/BoothIssuePage'));
const LiveCommandMapPage = React.lazy(() => import('./pages/safety/LiveCommandMapPage'));
const IncidentsLogPage = React.lazy(() => import('./pages/safety/IncidentsLogPage'));
const AuditAnalyticsPage = React.lazy(() => import('./pages/safety/AuditAnalyticsPage'));
const RevenueDashboardPage = React.lazy(() => import('./pages/safety/RevenueDashboardPage'));

function RootRedirect() {
  const { isAuthenticated, user } = useAuth();
  if (!isAuthenticated || !user) {
    return <Navigate to="/login" replace />;
  }
  return <Navigate to={resolveHomeRouteForUser(user)} replace />;
}

function WorkspaceContainer({ children }) {
  const { persona } = useAuth();
  return (
    <div className="app-root" data-workspace={persona || 'PUBLIC'}>
      <Navbar />
      <ToastHost />
      {children}
    </div>
  );
}

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <WorkspaceContainer>
          <Suspense fallback={<div className="page-shell"><div className="card">Loading SAFAR workspace...</div></div>}>
            <Routes>
              <Route path="/" element={<RootRedirect />} />
              <Route path="/login" element={<LoginPage />} />

              {/* 1. Tourist Highland Sovereign Pass & Marketplace */}
              <Route
                path="/tourist/explore"
                element={
                  <ProtectedRoute allowedRoles={['TOURIST']}>
                    <TouristExplorePage />
                  </ProtectedRoute>
                }
              />

              {/* 2. Operator Workspaces (Sub-Role Isolated: HOTEL, CAB, BIKE) */}
              <Route
                path="/operator/verify"
                element={
                  <ProtectedRoute allowedRoles={['OPERATOR']} allowedSubRoles={['HOTEL', 'CAB', 'BIKE']}>
                    <VerifyTouristPage />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/operator/form3/:code"
                element={
                  <ProtectedRoute allowedRoles={['OPERATOR']} allowedSubRoles={['HOTEL']}>
                    <Form3Page />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/operator/listings"
                element={
                  <ProtectedRoute allowedRoles={['OPERATOR']} allowedSubRoles={['HOTEL', 'CAB', 'BIKE']}>
                    <OperatorListingsPage />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/operator/trips"
                element={
                  <ProtectedRoute allowedRoles={['OPERATOR']} allowedSubRoles={['CAB']}>
                    <CabTripsPage />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/operator/payouts"
                element={
                  <ProtectedRoute allowedRoles={['OPERATOR']} allowedSubRoles={['HOTEL', 'CAB', 'BIKE']}>
                    <OperatorPayoutsPage />
                  </ProtectedRoute>
                }
              />

              {/* 3. Border / Airport Booth Kiosk (Strictly BOOTH only) */}
              <Route
                path="/safety/booth"
                element={
                  <ProtectedRoute allowedRoles={['SAFETY']} allowedSubRoles={['BOOTH']}>
                    <BoothIssuePage />
                  </ProtectedRoute>
                }
              />

              {/* 4. Police Tactical & State Revenue Command (Strictly POLICE only) */}
              <Route
                path="/safety/map"
                element={
                  <ProtectedRoute allowedRoles={['SAFETY']} allowedSubRoles={['POLICE']}>
                    <LiveCommandMapPage />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/safety/incidents"
                element={
                  <ProtectedRoute allowedRoles={['SAFETY']} allowedSubRoles={['POLICE']}>
                    <IncidentsLogPage />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/safety/audit"
                element={
                  <ProtectedRoute allowedRoles={['SAFETY']} allowedSubRoles={['POLICE']}>
                    <AuditAnalyticsPage />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/safety/revenue"
                element={
                  <ProtectedRoute allowedRoles={['SAFETY']} allowedSubRoles={['POLICE']}>
                    <RevenueDashboardPage />
                  </ProtectedRoute>
                }
              />

              <Route path="*" element={<RootRedirect />} />
            </Routes>
          </Suspense>
        </WorkspaceContainer>
      </BrowserRouter>
    </AuthProvider>
  );
}
