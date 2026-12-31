import axios from 'axios';

export const TOKEN_STORAGE_KEY = 'safar_jwt_token';
export const USER_STORAGE_KEY = 'safar_auth_user';

export function readAuthToken() {
  if (typeof window === 'undefined') return null;
  return sessionStorage.getItem(TOKEN_STORAGE_KEY) || localStorage.getItem(TOKEN_STORAGE_KEY);
}

export function writeAuthToken(token) {
  if (typeof window === 'undefined') return;
  localStorage.removeItem(TOKEN_STORAGE_KEY);
  if (token) {
    sessionStorage.setItem(TOKEN_STORAGE_KEY, token);
  } else {
    sessionStorage.removeItem(TOKEN_STORAGE_KEY);
  }
}

export function clearStoredAuth() {
  if (typeof window === 'undefined') return;
  sessionStorage.removeItem(TOKEN_STORAGE_KEY);
  sessionStorage.removeItem(USER_STORAGE_KEY);
  localStorage.removeItem(TOKEN_STORAGE_KEY);
  localStorage.removeItem(USER_STORAGE_KEY);
}

export function resolveApiBaseUrl() {
  // Empty string = same-origin (Vite dev proxy, Caddy reverse proxy, or AWS Amplify /api/* rewrite).
  // Set VITE_API_BASE_URL=https://<backend-host> when hosting frontend on AWS Amplify cross-origin.
  return String(import.meta.env.VITE_API_BASE_URL || '').replace(/\/$/, '');
}

const axiosClient = axios.create({
  baseURL: resolveApiBaseUrl(),
  timeout: 15000,
  withCredentials: true,
  headers: {
    'Content-Type': 'application/json',
    'X-Requested-With': 'SAFAR-Web',
  },
});

axiosClient.interceptors.request.use((config) => {
  const token = readAuthToken();
  if (token && token !== 'cookie-session') {
    config.headers.Authorization = `Bearer ${token}`;
  }
  config.headers['X-Requested-With'] = 'SAFAR-Web';
  return config;
});

axiosClient.interceptors.response.use(
  (response) => response,
  (error) => {
    const url = error?.config?.url || '';
    if (
      error?.response?.status === 401 &&
      !url.includes('/api/auth/login') &&
      !url.includes('/api/auth/logout')
    ) {
      clearStoredAuth();
      if (typeof window !== 'undefined') {
        window.dispatchEvent(new CustomEvent('safar:unauthorized'));
      }
    }
    return Promise.reject(error);
  }
);

export default axiosClient;
