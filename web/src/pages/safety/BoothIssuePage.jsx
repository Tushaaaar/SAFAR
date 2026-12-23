import React from 'react';
import StatusBadge from '../../components/StatusBadge.jsx';

export default function BoothIssuePage() {
  return (
    <section className="safar-card" style={{ padding: '1.5rem' }}>
      <div className="safar-page-header" style={{ marginBottom: '0.5rem' }}>
        <div>
          <p className="safar-eyebrow">Route /safety/booth · Block 1 Slot</p>
          <h1 className="safar-h1">Tourism Safety Booth — Digital ID Issuance</h1>
        </div>
        <StatusBadge status="ACTIVE" label="BLOCK 1 SLOT" />
      </div>
      <p className="safar-lead">Reserved for Member 1 encrypted Digital ID issuance, QR card, and revocation table.</p>
    </section>
  );
}
