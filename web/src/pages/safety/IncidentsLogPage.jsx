import React from 'react';
import StatusBadge from '../../components/StatusBadge.jsx';

export default function IncidentsLogPage() {
  return (
    <section className="safar-card" style={{ padding: '1.5rem' }}>
      <div className="safar-page-header" style={{ marginBottom: '0.5rem' }}>
        <div>
          <p className="safar-eyebrow">Route /safety/incidents · Block 4 Slot</p>
          <h1 className="safar-h1">Immutable Incident Evidence Log</h1>
        </div>
        <StatusBadge status="ACTIVE" label="BLOCK 4 SLOT" />
      </div>
      <p className="safar-lead">Reserved for Member 4 append-only incident timeline and risk-zone polygon manager.</p>
    </section>
  );
}
