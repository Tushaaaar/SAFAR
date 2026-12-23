import React from 'react';
import { Link, Navigate, useLocation } from 'react-router-dom';
import { getHomeRouteForRole, useAuth } from './AuthContext.jsx';
import StatusBadge from '../components/StatusBadge.jsx';

export default function ProtectedRoute({ allowedRoles, children }) {
  const { isAuthenticated, user } = useAuth();
  const location = useLocation();

  if (!isAuthenticated) {
    return <Navigate to="/login" state={{ from: location.pathname }} replace />;
  }

  if (Array.isArray(allowedRoles) && allowedRoles.length > 0 && !allowedRoles.includes(user.role)) {
    const fallbackPath = getHomeRouteForRole(user.role);
    return (
      <section className="safar-card" style={{ padding: '1.75rem', maxWidth: '620px', margin: '2rem auto' }} role="alert">
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '0.75rem' }}>
          <span className="safar-eyebrow" style={{ margin: 0 }}>HTTP 403 · Role Isolation Guard</span>
          <StatusBadge status="BLOCKED" label="ACCESS RESTRICTED" />
        </div>
        <h1 className="safar-h1" style={{ fontSize: '1.3rem', marginBottom: '0.5rem' }}>
          This desk requires {allowedRoles.join(' or ')} clearance
        </h1>
        <p style={{ margin: '0 0 1.25rem', color: 'var(--safar-muted)', fontSize: '0.92rem' }}>
          Signed in as <strong className="safar-mono">{user.username}</strong> ({user.role}
          {user.subRole ? ` · ${user.subRole}` : ''}). Route{' '}
          <code className="safar-mono">{location.pathname}</code> is isolated to{' '}
          <strong className="safar-mono">{allowedRoles.join(', ')}</strong> accounts.
        </p>
        <Link to={fallbackPath} className="safar-btn safar-btn-primary" style={{ textDecoration: 'none' }}>
          Return to Authorized Desk
        </Link>
      </section>
    );
  }

  return children;
}
