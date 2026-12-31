import React, { useEffect, useId, useRef, useState } from 'react';
import { Html5Qrcode } from 'html5-qrcode';

export default function QrCameraScanner({ onDecoded }) {
  const rawId = useId().replace(/:/g, '');
  const regionId = `safar_qr_region_${rawId}`;
  const scannerRef = useRef(null);
  const [cameraActive, setCameraActive] = useState(false);
  const [scanError, setScanError] = useState('');

  useEffect(() => {
    return () => {
      if (scannerRef.current) {
        scannerRef.current
          .stop()
          .catch(() => {})
          .finally(() => {
            scannerRef.current = null;
          });
      }
    };
  }, []);

  const startWebcam = async () => {
    setScanError('');
    try {
      const qr = new Html5Qrcode(regionId);
      scannerRef.current = qr;
      setCameraActive(true);
      await qr.start(
        { facingMode: 'environment' },
        { fps: 10, qrbox: { width: 220, height: 220 } },
        (decodedText) => {
          onDecoded?.(decodedText);
          stopWebcam();
        },
        () => {}
      );
    } catch (err) {
      setCameraActive(false);
      scannerRef.current = null;
      setScanError('Webcam unavailable — upload a QR image below or paste token.');
    }
  };

  const stopWebcam = async () => {
    if (!scannerRef.current) {
      setCameraActive(false);
      return;
    }
    try {
      await scannerRef.current.stop();
    } catch {
      // Ignore already stopped state
    } finally {
      scannerRef.current = null;
      setCameraActive(false);
    }
  };

  const handleImageUpload = async (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setScanError('');
    try {
      const qr = new Html5Qrcode(regionId);
      const decoded = await qr.scanFile(file, true);
      onDecoded?.(decoded);
    } catch {
      setScanError('No valid SAFAR QR code detected in the selected image.');
    }
  };

  return (
    <div style={{ border: '1px dashed var(--border)', borderRadius: '0.7rem', padding: '0.85rem', background: 'var(--surface-alt)' }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.6rem', flexWrap: 'wrap' }}>
        <span style={{ fontSize: '0.82rem', fontWeight: 700 }}>
          Optical QR Scanner (Live Camera or Pass Screenshot)
        </span>
        <div style={{ display: 'flex', gap: '0.45rem', flexWrap: 'wrap' }}>
          {!cameraActive ? (
            <button type="button" className="btn btn-outline" style={{ padding: '0.32rem 0.7rem', fontSize: '0.8rem' }} onClick={startWebcam}>
              Start Webcam Scan
            </button>
          ) : (
            <button type="button" className="btn btn-danger" style={{ padding: '0.32rem 0.7rem', fontSize: '0.8rem' }} onClick={stopWebcam}>
              Stop Webcam
            </button>
          )}
          <label className="btn btn-outline" style={{ padding: '0.32rem 0.7rem', fontSize: '0.8rem', cursor: 'pointer' }}>
            Scan QR Image
            <input type="file" accept="image/*" style={{ display: 'none' }} onChange={handleImageUpload} />
          </label>
        </div>
      </div>

      <div id={regionId} style={{ marginTop: cameraActive ? '0.75rem' : 0, maxWidth: 320 }} />

      {scanError && (
        <div style={{ fontSize: '0.78rem', color: 'var(--danger)', marginTop: '0.45rem' }}>
          {scanError}
        </div>
      )}
    </div>
  );
}
