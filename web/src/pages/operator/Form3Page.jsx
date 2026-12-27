import React from 'react';
import { Link, useParams } from 'react-router-dom';

export default function Form3Page() {
  const { code } = useParams();
  return (
    <div className="page-shell">
      <div className="card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.75rem' }}>
          <h2 style={{ margin: 0 }}>Statutory Foreign Guest Form III</h2>
          <Link to="/operator/verify" className="btn btn-outline">Back to Verify</Link>
        </div>
        <p style={{ color: 'var(--muted)' }}>
          24-hour FRRO statutory check-in summary for Digital Tourist ID <code>{code}</code> (Zero raw passport storage on operator terminal).
        </p>
      </div>
    </div>
  );
}
