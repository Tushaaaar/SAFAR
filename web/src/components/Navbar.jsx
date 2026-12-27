import React from 'react';
import { NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import StatusBadge from './StatusBadge';

const NAV_BY_ROLE = {
  TOURIST: [
    { to: '/tourist/explore', label: 'Explore & Book (Razorpay)' },
  ],
  OPERATOR: [
    { to: '/operator/verify', label: 'Zero-PII Verify' },
    { to: '/operator/listings', label: 'My Listings' },
    { to: '/operator/trips', label: 'Cab Trips' },
    { to: '/operator/payouts', label: 'Escrow Payouts' },
  ],
  SAFETY: [
    { to: '/safety/map', label: 'Live Command Map' },
    { to: '/safety/booth', label: 'Booth Issue ID' },
    { to: '/safety/incidents', label: 'Incidents Log' },
    { to: '/safety/audit', label: 'Blockchain Audit' },
    { to: '/safety/revenue', label: 'Commission & Ledger' },
  ],
};

export default function Navbar() {
  const { user, isAuthenticated, logout } = useAuth();
  const navigate = useNavigate();

  if (!isAuthenticated || !user) {
    return null;
  }

  const links = NAV_BY_ROLE[user.role] || [];

  const handleLogout = () => {
    logout();
    navigate('/login', { replace: true });
  };

  return (
    <header className="navbar">
      <div className="navbar-brand">
        <span>SAFAR v3.3</span>
        <StatusBadge status={user.subRole ? `${user.role} · ${user.subRole}` : user.role} />
      </div>

      <nav className="navbar-links">
        {links.map((item) => (
          <NavLink
            key={item.to}
            to={item.to}
            className={({ isActive }) => (isActive ? 'nav-link active' : 'nav-link')}
          >
            {item.label}
          </NavLink>
        ))}
      </nav>

      <div className="navbar-user">
        <span>{user.username}</span>
        <button type="button" className="btn btn-outline" style={{ color: '#fff', borderColor: '#334155', padding: '0.35rem 0.7rem' }} onClick={handleLogout}>
          Sign Out
        </button>
      </div>
    </header>
  );
}
