import React from 'react';
import StatusBadge from '../../components/StatusBadge';

export default function TouristExplorePage() {
  return (
    <div className="page-shell">
      <div className="card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.75rem' }}>
          <h2 style={{ margin: 0 }}>Explore SAFAR-Verified Shillong Stays, Cabs, Bikes &amp; Tours</h2>
          <StatusBadge status="VERIFIED" label="Razorpay Test Mode + Escrow Protected" />
        </div>
        <p style={{ color: 'var(--muted)' }}>
          Book verified operators with Zero-PII QR check-in, live PostGIS route monitoring, and automatic safety-coupled escrow protection (`ON_HOLD_SAFETY`).
        </p>
      </div>
    </div>
  );
}
