export function formatInrFromPaise(paise) {
  const rupees = Number(paise || 0) / 100;
  return `₹${rupees.toLocaleString('en-IN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })}`;
}

export function formatInrWhole(amountInr) {
  return `₹${Math.round(Number(amountInr || 0)).toLocaleString('en-IN')}`;
}

export function buildSandboxPaymentProof(gatewayOrderId, customPaymentId) {
  const suffix = Math.random().toString(36).slice(2, 12);
  const gatewayPaymentId = customPaymentId || `pay_sandbox_${suffix}`;
  return {
    gatewayOrderId,
    gatewayPaymentId,
    gatewaySignature: `sandbox_sig_${gatewayOrderId}_${gatewayPaymentId}`,
  };
}

export function computeRevenueProjection({
  monthlyTourists = 10_000,
  avgSpendInr = 4_000,
  avgCommissionPct = 12,
} = {}) {
  const tourists = Math.max(0, Number(monthlyTourists) || 0);
  const spend = Math.max(0, Number(avgSpendInr) || 0);
  const commPct = Math.max(0, Number(avgCommissionPct) || 0);

  const monthlyGmvInr = Math.round(tourists * spend);
  const monthlySafarCommissionInr = Math.round((monthlyGmvInr * commPct) / 100);
  const monthlyGstInr = Math.round((monthlySafarCommissionInr * 18) / 100);
  const monthlyTcsInr = Math.round((monthlyGmvInr * 5) / 1000);
  const monthlyOperatorNetInr =
    monthlyGmvInr - monthlySafarCommissionInr - monthlyGstInr - monthlyTcsInr;

  return {
    monthlyGmvInr,
    annualGmvInr: monthlyGmvInr * 12,
    monthlySafarCommissionInr,
    annualSafarCommissionInr: monthlySafarCommissionInr * 12,
    monthlyGstInr,
    monthlyTcsInr,
    monthlyOperatorNetInr,
  };
}
