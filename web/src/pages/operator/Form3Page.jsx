import React from 'react';
import { useParams } from 'react-router-dom';
import StatusBadge from '../../components/StatusBadge.jsx';

export default function Form3Page() {
  const { code } = useParams();

  return (
    <section className="safar-card" style={{ padding: '1.5rem' }}>
      <div className="safar-page-header" style={{ marginBottom: '0.5rem' }}>
        <div>
          <p className="safar-eyebrow">Route /operator/form3/:code · Block 2 Slot</p>
          <h1 className="safar-h1">Statutory Form III Pre-Fill Helper</h1>
        </div>
        <StatusBadge status="DEADLINE" label="24H FRRO WINDOW" />
      </div>
      <p className="safar-lead">
        Foreign guest statutory pre-fill slot for tourist code <strong className="safar-mono">{code}</strong>.
      </p>
    </section>
  );
}
