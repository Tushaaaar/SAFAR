import React from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { isPersonaAllowedOnRoute, resolveHomeRouteForUser } from '../utils/personaWorkspaces';
import { useAuth } from './AuthContext';

export default function ProtectedRoute({ allowedRoles, allowedSubRoles, children }) {
  const { user, isAuthenticated, loading } = useAuth();
  const location = useLocation();

  if (loading) {
    return (
      <div className="page-shell">
        <div className="card">Synchronizing isolated SAFAR workspace...</div>
      </div>
    );
  }

  if (!isAuthenticated || !user) {
    return <Navigate to="/login" replace state={{ from: location }} />;
  }

  if (Array.isArray(allowedRoles) && allowedRoles.length > 0 && !allowedRoles.includes(user.role)) {
    return <Navigate to={resolveHomeRouteForUser(user)} replace />;
  }

  if (Array.isArray(allowedSubRoles) && allowedSubRoles.length > 0) {
    const sub = user.subRole ? String(user.subRole).toUpperCase() : '';
    if (!allowedSubRoles.includes(sub)) {
      return <Navigate to={resolveHomeRouteForUser(user)} replace />;
    }
  }

  if (!isPersonaAllowedOnRoute(user, location.pathname)) {
    return <Navigate to={resolveHomeRouteForUser(user)} replace />;
  }

  return children;
}
