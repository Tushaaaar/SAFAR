import React from 'react';
import { useNavigate } from 'react-router-dom';
import { getHomeRouteForRole, useAuth } from '../auth/AuthContext.jsx';
import StatusBadge from '../components/StatusBadge.jsx';

export default function LoginPage() {
  const { isAuthenticated, user, loginAsDemoRole } = useAuth();
  const navigate = useNavigate();

  const enterRole = (role, subRole, username) => {
    loginAsDemoRole(role, subRole, username);
    navigate(getHomeRouteForRole(role));
  };

  return (
    <section className="safar-card" style={{ maxWidth: '520px', margin: '1.5rem auto', padding: '1.75rem' }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.75rem' }}>
        <p className="safar-eyebrow" style={{ margin: 0 }}>Route /login · Block 1 Slot</p>
        <StatusBadge status="ACTIVE" label="SHELL READY" />
      </div>
      <h1 className="safar-h1">SAFAR Staff Sign-In</h1>
      <p className="safar-lead" style={{ marginBottom: '1.25rem' }}>
        Shared web shell route slot reserved for Member 1 live JWT login integration. Use a seeded desk role below to
        inspect role-guarded routes in mock mode:
      </p>

      <div style={{ display: 'grid', gap: '0.65rem' }}>
        <button
          type="button"
          className="safar-btn safar-btn-primary"
          onClick={() => enterRole('OPERATOR', 'HOTEL', 'hotel1')}
        >
          Continue as Operator Desk (hotel1 · OPERATOR)
        </button>
        <button
          type="button"
          className="safar-btn safar-btn-outline"
          onClick={() => enterRole('SAFETY', 'BOOTH', 'booth1')}
        >
          Continue as Safety &amp; Booth Command (booth1 · SAFETY)
        </button>
      </div>

      {isAuthenticated && (
        <p style={{ marginTop: '1rem', fontSize: '0.84rem', color: 'var(--safar-muted)' }}>
          Active session: <strong className="safar-mono">{user.username}</strong> ({user.role})
        </p>
      )}
    </section>
  );
}
