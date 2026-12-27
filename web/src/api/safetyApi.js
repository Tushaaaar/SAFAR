import axiosClient from './axiosClient';

export async function triggerDevTestAlert(payload = {}) {
  const res = await axiosClient.post('/api/dev/test-alert', payload);
  return res.data;
}
