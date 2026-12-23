import React from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import { getHomeRouteForRole, useAuth } from '../auth/AuthContext.jsx';
import StatusBadge from './StatusBadge.jsx';

const OPERATOR_LINKS = [
  { to: '/operator/verify', label: 'Verify ID' },
  { to: '/operator/form3/SAFAR-2026-0001', label: 'Form III' },
  { to: '/operator/trips', label: 'Cab Trips' },
];

const SAFETY_LINKS = [
  { to: '/safety/booth', label: 'Booth Issue' },
  { to: '/safety/map', label: 'Command Map' },
  { to: '/safety/incidents', label: 'Incidents' },
  { to: '/safety/audit', label: 'Trust & AI Audit' },
];

export default function Navbar() {
  const { user, isAuthenticated, useMocks, loginAsDemoRole, logout } = useAuth();
  const navigate = useNavigate();

  const navLinks =
    user?.role === 'OPERATOR'
      ? OPERATOR_LINKS
      : user?.role === 'SAFETY'
        ? SAFETY_LINKS
        : [];

  const handleQuickDemoSwitch = (role, subRole, username, targetPath) => {
    loginAsDemoRole(role, subRole, username);
    navigate(targetPath);
  };

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  const homePath = isAuthenticated ? getHomeRouteForRole(user.role) : '/login';

  return (
    <header className="safar-navbar">
      <div className="safar-navbar-inner">
        <Link to={homePath} className="safar-brand">
          <div className="safar-crest" aria-hidden="true">SF</div>
          <div>
            <div className="safar-brand-title">SAFAR PORTAL</div>
            <div className="safar-brand-sub">DoNER Tourist Safety &amp; Zero-PII Identity</div>
          </div>
        </Link>

        {isAuthenticated && navLinks.length > 0 && (
          <nav className="safar-nav-links" aria-label="Primary navigation">
            {navLinks.map((item) => (
              <NavLink
                key={item.to}
                to={item.to}
                className={({ isActive }) => `safar-nav-link${isActive ? ' active' : ''}`}
              >
                {item.label}
              </NavLink>
            ))}
          </nav>
        )}

        <div className="safar-nav-controls">
          {useMocks && (
            <div style={{ display: 'flex', alignItems: 'center', gap: '0.35rem' }}>
              <StatusBadge status="PENDING" label="MOCK SHELL" />
              <button
                type="button"
                className="safar-btn safar-btn-ghost"
                onClick={() => handleQuickDemoSwitch('OPERATOR', 'HOTEL', 'hotel1', '/operator/verify')}
              >
                Operator Desk
              </button>
              <button
                type="button"
                className="safar-btn safar-btn-ghost"
                onClick={() => handleQuickDemoSwitch('SAFETY', 'BOOTH', 'booth1', '/safety/booth')}
              >
                Safety Command
              </button>
            </div>
          )}

          {isAuthenticated ? (
            <>
              <div className="safar-user-chip">
                <span className="safar-mono" style={{ fontWeight: 700 }}>{user.username}</span>
                <span style={{ opacity: 0.7 }}>·</span>
                <span className="safar-mono" style={{ fontSize: '0.74rem', color: '#93c5fd' }}>
                  {user.role}{user.subRole ? `/${user.subRole}` : ''}
                </span>
              </div>
              <button type="button" className="safar-btn safar-btn-ghost" onClick={handleLogout}>
                Sign out
              </button>
            </>
          ) : (
            <NavLink to="/login" className="safar-btn safar-btn-ghost" style={{ textDecoration: 'none' }}>
              Sign in
            </NavLink>
          )}
        </div>
      </div>
    </header>
  );
}
