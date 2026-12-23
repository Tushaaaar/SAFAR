import React from 'react';
import StatusBadge from '../../components/StatusBadge.jsx';

export default function CabTripsPage() {
  return (
    <section className="safar-card" style={{ padding: '1.5rem' }}>
      <div className="safar-page-header" style={{ marginBottom: '0.5rem' }}>
        <div>
          <p className="safar-eyebrow">Route /operator/trips · Block 3 Slot</p>
          <h1 className="safar-h1">Monitored Cab Route Assignment</h1>
        </div>
        <StatusBadge status="ACTIVE" label="BLOCK 3 SLOT" />
      </div>
      <p className="safar-lead">Reserved for Member 3 Leaflet route builder and active cab trip table.</p>
    </section>
  );
}
