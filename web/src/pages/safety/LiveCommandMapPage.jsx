import React from 'react';
import StatusBadge from '../../components/StatusBadge.jsx';

export default function LiveCommandMapPage() {
  return (
    <section className="safar-card" style={{ padding: '1.5rem' }}>
      <div className="safar-page-header" style={{ marginBottom: '0.5rem' }}>
        <div>
          <p className="safar-eyebrow">Route /safety/map · Block 4 Slot</p>
          <h1 className="safar-h1">Live Safety Command Map &amp; STOMP Feed</h1>
        </div>
        <StatusBadge status="LIVE" label="BLOCK 4 SLOT" />
      </div>
      <p className="safar-lead">Reserved for Member 4 70/30 Leaflet command map, STOMP feed, and Dual-PIN drawer.</p>
    </section>
  );
}
