import React from 'react';
import { NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import StatusBadge from './StatusBadge';

export default function Navbar() {
  const { user, workspace, persona, isAuthenticated, logout } = useAuth();
  const navigate = useNavigate();

  if (!isAuthenticated || !user) {
    return null;
  }

  const links = workspace?.allowedRoutes || [];
  const orgTitle = workspace?.organization?.orgName || workspace?.workspaceTitle || 'SAFAR v3.3';

  const handleLogout = () => {
    logout();
    navigate('/login', { replace: true });
  };

  return (
    <header className="navbar">
      <div className="navbar-brand">
        <div>
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.55rem' }}>
            <span className="brand-mark">SAFAR</span>
            <StatusBadge status={persona === 'POLICE' ? 'LIVE' : 'VERIFIED'} label={persona} />
          </div>
          <div className="brand-subtitle">{orgTitle}</div>
        </div>
      </div>

      <nav className="navbar-links">
        {links.map((item) => (
          <NavLink
            key={item.to}
            to={item.to}
            className={({ isActive }) => (isActive ? 'nav-link active' : 'nav-link')}
          >
            <span>{item.label}</span>
            {item.badge && <span className="nav-pill-tag">{item.badge}</span>}
          </NavLink>
        ))}
      </nav>

      <div className="navbar-user">
        <div style={{ textAlign: 'right' }}>
          <div className="mono" style={{ fontWeight: 700, fontSize: '0.82rem' }}>{user.username}</div>
          {workspace?.organization?.gstin && (
            <div className="mono" style={{ fontSize: '0.68rem', opacity: 0.72 }}>
              GSTIN {workspace.organization.gstin}
            </div>
          )}
        </div>
        <button
          type="button"
          className="btn btn-outline"
          style={{ color: '#fff', borderColor: 'rgba(255,255,255,0.28)', padding: '0.38rem 0.78rem', fontSize: '0.82rem' }}
          onClick={handleLogout}
        >
          Switch Persona
        </button>
      </div>
    </header>
  );
}
