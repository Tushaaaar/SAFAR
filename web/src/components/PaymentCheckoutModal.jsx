import React, { useState } from 'react';
import { verifyTouristBookingPayment } from '../api/marketplaceApi';
import { DEMO_MODE } from '../utils/appMode';
import { buildSandboxPaymentProof, formatInrFromPaise } from '../utils/moneyAndProjection';
import StatusBadge from './StatusBadge';

function loadRazorpaySdk() {
  return new Promise((resolve) => {
    if (typeof window !== 'undefined' && window.Razorpay) {
      resolve(true);
      return;
    }
    const script = document.createElement('script');
    script.src = 'https://checkout.razorpay.com/v1/checkout.js';
    script.onload = () => resolve(true);
    script.onerror = () => resolve(false);
    document.body.appendChild(script);
  });
}

export default function PaymentCheckoutModal({ checkoutSession, onClose, onVerified }) {
  const [method, setMethod] = useState('UPI');
  const [upiId, setUpiId] = useState('success@razorpay');
  const [processing, setProcessing] = useState(false);
  const [error, setError] = useState('');

  if (!checkoutSession) return null;
  const { booking, paymentOrder } = checkoutSession;
  const isLiveRazorpay =
    paymentOrder?.gatewayMode === 'RAZORPAY' && Boolean(paymentOrder?.razorpayKeyId);
  const isTestKey = String(paymentOrder?.razorpayKeyId || '').startsWith('rzp_test_');
  const allowSandboxForm = DEMO_MODE && paymentOrder?.gatewayMode === 'SANDBOX';

  const handleRazorpayCheckout = async () => {
    setError('');
    setProcessing(true);
    const loaded = await loadRazorpaySdk();
    if (!loaded || !window.Razorpay) {
      setProcessing(false);
      setError(
        DEMO_MODE
          ? 'Razorpay SDK unavailable offline — use Sandbox mode in local demo.'
          : 'Unable to reach Razorpay Checkout. Check your internet connection and retry.'
      );
      return;
    }

    const rzp = new window.Razorpay({
      key: paymentOrder.razorpayKeyId,
      amount: paymentOrder.amountPaise,
      currency: paymentOrder.currency || 'INR',
      name: 'SAFAR Meghalaya Escrow',
      description: `${booking.bookingCode} · ${booking.listingTitle}`,
      order_id: paymentOrder.gatewayOrderId,
      handler: async (response) => {
        try {
          const verified = await verifyTouristBookingPayment(booking.id, {
            gatewayOrderId: response.razorpay_order_id,
            gatewayPaymentId: response.razorpay_payment_id,
            gatewaySignature: response.razorpay_signature,
          });
          onVerified?.(verified);
        } catch (err) {
          setError(err?.response?.data?.message || err?.message || 'Signature verification failed');
        } finally {
          setProcessing(false);
        }
      },
      modal: {
        ondismiss: () => setProcessing(false),
      },
    });
    rzp.open();
  };

  const handleSandboxCapture = async (e) => {
    e.preventDefault();
    setError('');
    setProcessing(true);
    try {
      const proof = buildSandboxPaymentProof(paymentOrder.gatewayOrderId);
      const verified = await verifyTouristBookingPayment(booking.id, proof);
      onVerified?.(verified);
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Payment capture verification failed');
    } finally {
      setProcessing(false);
    }
  };

  return (
    <div className="modal-backdrop">
      <div className="modal-card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.75rem' }}>
          <div>
            <div style={{ fontSize: '0.78rem', color: 'var(--muted)', fontWeight: 700 }}>
              SAFAR VERIFIED ESCROW CHECKOUT
            </div>
            <h3 style={{ margin: '0.2rem 0 0' }}>{booking.listingTitle}</h3>
          </div>
          <StatusBadge status={paymentOrder?.gatewayMode || 'SANDBOX'} />
        </div>

        <div style={{ background: 'var(--surface-alt)', padding: '0.9rem', borderRadius: '0.6rem', display: 'grid', gap: '0.4rem', fontSize: '0.88rem', marginBottom: '1rem' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between' }}>
            <span>Booking Code &amp; Order</span>
            <code>{booking.bookingCode} · {paymentOrder.gatewayOrderId}</code>
          </div>
          <div style={{ display: 'flex', justifyContent: 'space-between' }}>
            <span>Server-Priced Gross ({booking.units} unit{booking.units > 1 ? 's' : ''})</span>
            <strong>{formatInrFromPaise(booking.grossPaise)}</strong>
          </div>
          <div style={{ display: 'flex', justifyContent: 'space-between', color: 'var(--muted)' }}>
            <span>SAFAR Commission ({(booking.commissionBps / 100).toFixed(1)}%)</span>
            <span>{formatInrFromPaise(booking.commissionPaise)}</span>
          </div>
          <div style={{ display: 'flex', justifyContent: 'space-between', color: 'var(--muted)' }}>
            <span>18% GST on Commission + 0.5% TCS</span>
            <span>{formatInrFromPaise(booking.gstPaise + booking.tcsPaise)}</span>
          </div>
          <div style={{ display: 'flex', justifyContent: 'space-between', borderTop: '1px solid var(--border)', paddingTop: '0.4rem' }}>
            <span>Operator Escrow Net (Released on QR/OTP/Trip)</span>
            <strong style={{ color: 'var(--ok)' }}>{formatInrFromPaise(booking.operatorNetPaise)}</strong>
          </div>
        </div>

        {isLiveRazorpay ? (
          <div style={{ display: 'grid', gap: '0.7rem' }}>
            <button type="button" className="btn" onClick={handleRazorpayCheckout} disabled={processing}>
              {processing
                ? 'Waiting for Razorpay...'
                : `Pay ${formatInrFromPaise(booking.grossPaise)} via Razorpay${isTestKey ? ' (Test Mode)' : ''}`}
            </button>
          </div>
        ) : allowSandboxForm ? (
          <form onSubmit={handleSandboxCapture} style={{ display: 'grid', gap: '0.8rem' }}>
            <div className="pill-tabs" style={{ marginBottom: 0 }}>
              <button type="button" className={method === 'UPI' ? 'pill-tab active' : 'pill-tab'} onClick={() => setMethod('UPI')}>
                Test UPI
              </button>
              <button type="button" className={method === 'CARD' ? 'pill-tab active' : 'pill-tab'} onClick={() => setMethod('CARD')}>
                Test Card
              </button>
            </div>

            {method === 'UPI' ? (
              <div>
                <label className="label">Razorpay Test VPA</label>
                <input className="input" value={upiId} onChange={(e) => setUpiId(e.target.value)} required />
              </div>
            ) : (
              <div>
                <label className="label">Test Card (HMAC-Verified Sandbox)</label>
                <input className="input" value="4111 1111 1111 1111 · Exp 12/29 · CVV 123" readOnly />
              </div>
            )}

            <button type="submit" className="btn" disabled={processing}>
              {processing ? 'Verifying HMAC & Posting 4-Account Ledger...' : `Pay ${formatInrFromPaise(booking.grossPaise)} Into SAFAR Escrow`}
            </button>
          </form>
        ) : (
          <div className="badge badge-danger" style={{ padding: '0.6rem 0.85rem' }}>
            Razorpay gateway order required in production mode.
          </div>
        )}

        {error && (
          <div className="badge badge-danger" style={{ marginTop: '0.75rem', padding: '0.55rem 0.8rem' }}>
            {error}
          </div>
        )}

        <div style={{ display: 'flex', justifyContent: 'flex-end', marginTop: '0.85rem' }}>
          <button type="button" className="btn btn-outline" onClick={onClose} disabled={processing}>
            Cancel
          </button>
        </div>
      </div>
    </div>
  );
}
