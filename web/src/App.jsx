import React from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import Navbar from './components/Navbar.jsx';
import ProtectedRoute from './auth/ProtectedRoute.jsx';
import { getHomeRouteForRole, useAuth } from './auth/AuthContext.jsx';

import LoginPage from './pages/LoginPage.jsx';
import VerifyTouristPage from './pages/operator/VerifyTouristPage.jsx';
import Form3Page from './pages/operator/Form3Page.jsx';
import CabTripsPage from './pages/operator/CabTripsPage.jsx';
import BoothIssuePage from './pages/safety/BoothIssuePage.jsx';
import LiveCommandMapPage from './pages/safety/LiveCommandMapPage.jsx';
import IncidentsLogPage from './pages/safety/IncidentsLogPage.jsx';
import AuditAnalyticsPage from './pages/safety/AuditAnalyticsPage.jsx';

function RootRedirect() {
  const { isAuthenticated, user } = useAuth();
  if (!isAuthenticated) {
    return <Navigate to="/login" replace />;
  }
  return <Navigate to={getHomeRouteForRole(user.role)} replace />;
}

export default function App() {
  return (
    <div className="safar-shell">
      <Navbar />
      <main className="safar-main">
        <Routes>
          <Route path="/" element={<RootRedirect />} />
          <Route path="/login" element={<LoginPage />} />

          <Route
            path="/operator/verify"
            element={
              <ProtectedRoute allowedRoles={['OPERATOR']}>
                <VerifyTouristPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/operator/form3/:code"
            element={
              <ProtectedRoute allowedRoles={['OPERATOR']}>
                <Form3Page />
              </ProtectedRoute>
            }
          />
          <Route
            path="/operator/trips"
            element={
              <ProtectedRoute allowedRoles={['OPERATOR']}>
                <CabTripsPage />
              </ProtectedRoute>
            }
          />

          <Route
            path="/safety/booth"
            element={
              <ProtectedRoute allowedRoles={['SAFETY']}>
                <BoothIssuePage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/safety/map"
            element={
              <ProtectedRoute allowedRoles={['SAFETY']}>
                <LiveCommandMapPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/safety/incidents"
            element={
              <ProtectedRoute allowedRoles={['SAFETY']}>
                <IncidentsLogPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/safety/audit"
            element={
              <ProtectedRoute allowedRoles={['SAFETY']}>
                <AuditAnalyticsPage />
              </ProtectedRoute>
            }
          />

          <Route path="*" element={<RootRedirect />} />
        </Routes>
      </main>
    </div>
  );
}
