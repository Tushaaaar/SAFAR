import axios from 'axios';

export const TOKEN_STORAGE_KEY = 'safar_token';
export const USER_STORAGE_KEY = 'safar_user';

const baseURL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080';

const axiosClient = axios.create({
  baseURL,
  headers: {
    'Content-Type': 'application/json',
  },
  timeout: 15000,
});

axiosClient.interceptors.request.use((config) => {
  const directToken = localStorage.getItem(TOKEN_STORAGE_KEY);
  let token = directToken;

  if (!token) {
    try {
      const storedUser = JSON.parse(localStorage.getItem(USER_STORAGE_KEY) || 'null');
      token = storedUser?.token || null;
    } catch {
      token = null;
    }
  }

  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

axiosClient.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error?.response?.status;
    const requestUrl = error?.config?.url || '';
    const isLoginAttempt = requestUrl.includes('/api/auth/login');

    if (status === 401 && !isLoginAttempt) {
      localStorage.removeItem(TOKEN_STORAGE_KEY);
      localStorage.removeItem(USER_STORAGE_KEY);
      window.dispatchEvent(new CustomEvent('safar:unauthorized'));
      if (window.location.pathname !== '/login') {
        window.location.assign('/login');
      }
    }
    return Promise.reject(error);
  }
);

export default axiosClient;
