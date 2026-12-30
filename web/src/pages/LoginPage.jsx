import React, { useState } from 'react';
import { Navigate, useNavigate } from 'react-router-dom';
import { getHomeRouteForRole, useAuth } from '../auth/AuthContext';

const DEMO_ACCOUNTS = [
  { username: 'booth1', label: 'Tourism Booth (M1)', roleTag: 'SAFETY · BOOTH', dest: '/safety/booth' },
  { username: 'police1', label: 'Police Command (M4/M5)', roleTag: 'SAFETY · POLICE', dest: '/safety/map' },
  { username: 'tourist1', label: 'Emily Watson (Tourist)', roleTag: 'TOURIST', dest: '/tourist/explore' },
  { username: 'hotel1', label: 'Pinewood Homestay (M2)', roleTag: 'OPERATOR · HOTEL', dest: '/operator/verify' },
  { username: 'cab1', label: 'Khasi Safe Cabs (M3)', roleTag: 'OPERATOR · CAB', dest: '/operator/trips' },
  { username: 'bike1', label: 'Himalayan Bikes (M2)', roleTag: 'OPERATOR · BIKE', dest: '/operator/verify' },
];

export default function LoginPage() {
  const { login, isAuthenticated, user } = useAuth();
  const navigate = useNavigate();
  const [username, setUsername] = useState('police1');
  const [password, setPassword] = useState('Safar@123');
  const [preferredDest, setPreferredDest] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  if (isAuthenticated && user) {
    return <Navigate to={getHomeRouteForRole(user.role)} replace />;
  }

  const performLogin = async (targetUser, targetPass, customDest = '') => {
    setError('');
    setSubmitting(true);
    try {
      const loggedIn = await login(targetUser, targetPass);
      navigate(customDest || getHomeRouteForRole(loggedIn.role), { replace: true });
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Sign-in failed. Check credentials or backend status.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleSubmit = (e) => {
    e.preventDefault();
    performLogin(username, password, preferredDest);
  };

  const handleSelectPersona = (acct) => {
    setUsername(acct.username);
    setPassword('Safar@123');
    setPreferredDest(acct.dest);
  };

  return (
    <div className="page-shell" style={{ maxWidth: 920, marginTop: '2.2rem' }}>
      <div className="grid-2">
        <div className="card">
          <div className="badge badge-ok" style={{ marginBottom: '0.6rem' }}>SIH25002 · SAFAR v3.3</div>
          <h2 style={{ marginTop: 0, marginBottom: '0.35rem' }}>Sign In to SAFAR</h2>
          <p style={{ color: 'var(--muted)', fontSize: '0.9rem', marginTop: 0 }}>
            Unified Smart Tourist Safety Monitoring, Zero-PII Digital Identity &amp; Verified Escrow Commission Platform.
          </p>

          <form onSubmit={handleSubmit} style={{ display: 'grid', gap: '0.95rem', marginTop: '1.1rem' }}>
            <div>
              <label className="label" htmlFor="safar-login-user">Username</label>
              <input
                id="safar-login-user"
                className="input"
                value={username}
                onChange={(e) => {
                  setUsername(e.target.value);
                  setPreferredDest('');
                }}
                autoComplete="username"
                required
              />
            </div>

            <div>
              <label className="label" htmlFor="safar-login-pass">Password</label>
              <input
                id="safar-login-pass"
                type="password"
                className="input"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                autoComplete="current-password"
                required
              />
            </div>

            {error && (
              <div className="badge badge-danger" style={{ padding: '0.6rem 0.8rem', borderRadius: '0.5rem' }}>
                {error}
              </div>
            )}

            <button type="submit" className="btn" disabled={submitting}>
              {submitting ? 'Authenticating...' : 'Sign In'}
            </button>
          </form>
        </div>

        <div className="card">
          <h3 style={{ marginTop: 0, marginBottom: '0.35rem' }}>1-Click Demo Role Switcher</h3>
          <p style={{ color: 'var(--muted)', fontSize: '0.86rem', marginTop: 0 }}>
            Select any seeded Meghalaya corridor account (`Safar@123`) or click Sign In Now.
          </p>

          <div style={{ display: 'grid', gap: '0.55rem' }}>
            {DEMO_ACCOUNTS.map((acct) => (
              <div
                key={acct.username}
                style={{
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  gap: '0.5rem',
                  padding: '0.6rem 0.75rem',
                  borderRadius: '0.55rem',
                  border: username === acct.username ? '1px solid var(--brand)' : '1px solid var(--border)',
                  background: username === acct.username ? 'var(--ok-bg)' : 'var(--surface-alt)',
                }}
              >
                <div onClick={() => handleSelectPersona(acct)} style={{ cursor: 'pointer', flex: 1 }}>
                  <div style={{ fontWeight: 700, fontSize: '0.88rem' }}>{acct.label}</div>
                  <div style={{ fontSize: '0.76rem', color: 'var(--muted)' }}>
                    <code>{acct.username}</code> · {acct.roleTag} → <code>{acct.dest}</code>
                  </div>
                </div>
                <button
                  type="button"
                  className="btn btn-outline"
                  style={{ padding: '0.35rem 0.65rem', fontSize: '0.8rem' }}
                  disabled={submitting}
                  onClick={() => performLogin(acct.username, 'Safar@123', acct.dest)}
                >
                  Open
                </button>
              </div>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}
