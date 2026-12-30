import axiosClient from './axiosClient';

export async function fetchRevenueSummary() {
  const res = await axiosClient.get('/api/safety/revenue/summary');
  return res.data;
}

export async function fetchRevenueLedger() {
  const res = await axiosClient.get('/api/safety/revenue/ledger');
  return res.data;
}

export async function fetchRevenueSettlements() {
  const res = await axiosClient.get('/api/safety/revenue/settlements');
  return res.data;
}

export async function fetchBookingInvoice(bookingId) {
  const res = await axiosClient.get(`/api/safety/revenue/invoices/${bookingId}`);
  return res.data;
}

export async function fetchOperatorPayoutDashboard() {
  const res = await axiosClient.get('/api/operator/payouts');
  return res.data;
}
