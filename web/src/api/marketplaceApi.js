import axiosClient from './axiosClient';

export async function fetchPublicListings() {
  const res = await axiosClient.get('/api/marketplace/listings');
  return res.data;
}
