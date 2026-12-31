import React, { useState } from 'react';
import { Navigate, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { DEMO_MODE } from '../utils/appMode';
import { resolveHomeRouteForUser } from '../utils/personaWorkspaces';

const WORKSPACE_CARDS = [
  {
    username: 'tourist1',
    persona: 'TOURIST',
    accent: '#0b4f4a',
    title: 'Emily Watson · Tourist Pass',
    subtitle: 'Highland Marketplace, Razorpay Escrow & Sovereign QR Pass',
    route: '/tourist/explore',
  },
  {
    username: 'police1',
    persona: 'POLICE',
    accent: '#0ea5e9',
    title: 'Police Tactical & Revenue Command',
    subtitle: 'Dark STOMP Map, Coercion Console, Chain Tamper & State Ledger',
    route: '/safety/map',
  },
  {
    username: 'booth1',
    persona: 'BOOTH',
    accent: '#1e3a8a',
    title: 'Border & Airport ID Kiosk',
    subtitle: 'AES-256-GCM KYC Intake, Blind-Index Dedup & Outbox Anchor',
    route: '/safety/booth',
  },
  {
    username: 'hotel1',
    persona: 'HOTEL',
    accent: '#7c2d12',
    title: 'Pinewood Heritage Homestay',
    subtitle: 'Webcam QR Check-In (Instant Escrow Release) & FRRO Form III',
    route: '/operator/verify',
  },
  {
    username: 'cab1',
    persona: 'CAB',
    accent: '#0369a1',
    title: 'Khasi Hills Safe Cabs',
    subtitle: 'PostGIS Corridor Route Dispatch, Boarding QR & Telemetry',
    route: '/operator/trips',
  },
  {
    username: 'bike1',
    persona: 'BIKE',
    accent: '#b45309',
    title: 'Shillong Himalayan Bike Rentals',
    subtitle: '2-Step Dual-Factor QR + 6-Digit Handover OTP Console',
    route: '/operator/verify',
  },
];

export default function LoginPage() {
  const { login, isAuthenticated, user } = useAuth();
  const navigate = useNavigate();
  const [username, setUsername] = useState(DEMO_MODE ? 'police1' : '');
  const [password, setPassword] = useState(DEMO_MODE ? 'Safar@123' : '');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  if (isAuthenticated && user) {
    return <Navigate to={resolveHomeRouteForUser(user)} replace />;
  }

  const performLogin = async (targetUser, targetPass) => {
    setError('');
    setSubmitting(true);
    try {
      const loggedIn = await login(targetUser, targetPass);
      navigate(resolveHomeRouteForUser(loggedIn), { replace: true });
    } catch (err) {
      setError(
        err?.response?.data?.message ||
          err?.message ||
          'Authentication failed — verify your credentials or network connection.'
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="page-shell" style={{ maxWidth: 1180, paddingTop: '2.2rem' }}>
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(340px, 1fr))', gap: '1.5rem', alignItems: 'stretch' }}>
        <div
          style={{
            background: 'linear-gradient(155deg, #072724 0%, #0b4f4a 65%, #115e59 100%)',
            color: '#f8fafc',
            borderRadius: '1.05rem',
            padding: '2rem',
            display: 'flex',
            flexDirection: 'column',
            justifyContent: 'space-between',
            boxShadow: '0 18px 36px rgba(8, 46, 43, 0.22)',
          }}
        >
          <div>
            <div className="mono" style={{ fontSize: '0.73rem', letterSpacing: '0.1em', textTransform: 'uppercase', color: '#5eead4', marginBottom: '0.65rem' }}>
              GOVERNMENT OF MEGHALAYA · CORRIDOR SAFETY INFRASTRUCTURE
            </div>
            <h1 style={{ margin: '0 0 0.65rem', fontSize: '1.95rem' }}>
              SAFAR v3.3 Sovereign Corridor Platform
            </h1>
            <p style={{ margin: 0, color: 'rgba(241, 245, 249, 0.82)', fontSize: '0.94rem' }}>
              Six strictly isolated operational workspaces connecting Zero-PII border identity, PostGIS dead-zone highway monitoring, voice coercion camouflage, and double-entry Razorpay escrow settlements.
            </p>
          </div>

          <form
            onSubmit={(e) => {
              e.preventDefault();
              performLogin(username, password);
            }}
            style={{
              marginTop: '1.75rem',
              background: 'rgba(7, 17, 24, 0.36)',
              border: '1px solid rgba(255, 255, 255, 0.16)',
              borderRadius: '0.85rem',
              padding: '1.25rem',
              display: 'grid',
              gap: '0.9rem',
            }}
          >
            <div>
              <label className="label" htmlFor="safar-login-user" style={{ color: '#cbd5e1' }}>
                Operator / Officer / Tourist ID
              </label>
              <input
                id="safar-login-user"
                className="input"
                style={{ background: 'rgba(255,255,255,0.95)', color: '#0f172a' }}
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                autoComplete="username"
                required
              />
            </div>

            <div>
              <label className="label" htmlFor="safar-login-pass" style={{ color: '#cbd5e1' }}>
                Passphrase
              </label>
              <input
                id="safar-login-pass"
                type="password"
                className="input"
                style={{ background: 'rgba(255,255,255,0.95)', color: '#0f172a' }}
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

            <button
              type="submit"
              className="btn"
              style={{ background: '#14b8a6', color: '#042f2e', fontWeight: 800 }}
              disabled={submitting}
            >
              {submitting
                ? 'Opening Isolated Workspace...'
                : username
                ? `Sign In as ${username}`
                : 'Sign In'}
            </button>
          </form>
        </div>

        {DEMO_MODE && (
        <div className="card" style={{ display: 'flex', flexDirection: 'column', justifyContent: 'space-between' }}>
          <div>
            <div className="eyebrow">6 Role-Isolated Production Consoles</div>
            <h2 style={{ margin: '0 0 0.35rem' }}>Launch Dedicated Persona Workspace</h2>
            <p style={{ margin: '0 0 1.1rem', fontSize: '0.88rem', color: 'var(--muted)' }}>
              Each login provisions an isolated navigation tree, tailored `/api/workspace/bootstrap` payload, and server-enforced `403` sub-role boundary.
            </p>

            <div style={{ display: 'grid', gap: '0.68rem' }}>
              {WORKSPACE_CARDS.map((card) => (
                <div
                  key={card.username}
                  style={{
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'center',
                    gap: '0.75rem',
                    padding: '0.78rem 0.95rem',
                    borderRadius: '0.7rem',
                    border: username === card.username ? `2px solid ${card.accent}` : '1px solid var(--border)',
                    borderLeft: `5px solid ${card.accent}`,
                    background: 'var(--surface-alt)',
                  }}
                >
                  <div
                    onClick={() => {
                      setUsername(card.username);
                      setPassword('Safar@123');
                    }}
                    style={{ cursor: 'pointer', flex: 1 }}
                  >
                    <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', flexWrap: 'wrap' }}>
                      <strong style={{ fontSize: '0.93rem' }}>{card.title}</strong>
                      <span
                        className="mono"
                        style={{
                          fontSize: '0.68rem',
                          fontWeight: 700,
                          padding: '0.12rem 0.45rem',
                          borderRadius: 999,
                          background: card.accent,
                          color: '#ffffff',
                        }}
                      >
                        {card.persona}
                      </span>
                    </div>
                    <div style={{ fontSize: '0.8rem', color: 'var(--muted)', marginTop: '0.15rem' }}>
                      {card.subtitle}
                    </div>
                    <div className="mono" style={{ fontSize: '0.72rem', color: 'var(--muted)', marginTop: '0.15rem' }}>
                      {card.username} → {card.route}
                    </div>
                  </div>

                  <button
                    type="button"
                    className="btn"
                    style={{ background: card.accent, padding: '0.45rem 0.85rem', fontSize: '0.81rem', whiteSpace: 'nowrap' }}
                    disabled={submitting}
                    onClick={() => performLogin(card.username, 'Safar@123')}
                  >
                    Enter
                  </button>
                </div>
              ))}
            </div>
          </div>
        </div>
        )}
      </div>
    </div>
  );
}
