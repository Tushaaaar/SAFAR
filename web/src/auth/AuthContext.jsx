import React, { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { TOKEN_STORAGE_KEY, USER_STORAGE_KEY } from '../api/axiosClient.js';

const AuthContext = createContext(null);

const USE_MOCKS = String(import.meta.env.VITE_USE_MOCKS ?? 'true').toLowerCase() === 'true';

function readStoredSession() {
  try {
    const rawUser = localStorage.getItem(USER_STORAGE_KEY);
    if (!rawUser) {
      return null;
    }
    const parsed = JSON.parse(rawUser);
    if (!parsed || !parsed.role) {
      return null;
    }
    return parsed;
  } catch {
    return null;
  }
}

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => readStoredSession());

  const login = useCallback((sessionPayload) => {
    const normalized = {
      token: sessionPayload.token || 'mock-jwt-token',
      username: sessionPayload.username,
      role: sessionPayload.role,
      subRole: sessionPayload.subRole || null,
      expiresAt: sessionPayload.expiresAt || null,
    };
    localStorage.setItem(TOKEN_STORAGE_KEY, normalized.token);
    localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(normalized));
    setUser(normalized);
    return normalized;
  }, []);

  const loginAsDemoRole = useCallback(
    (role, subRole, username) =>
      login({
        token: `demo-mock-${role.toLowerCase()}-jwt`,
        username,
        role,
        subRole,
        expiresAt: '2027-12-31T23:59:59Z',
      }),
    [login]
  );

  const logout = useCallback(() => {
    localStorage.removeItem(TOKEN_STORAGE_KEY);
    localStorage.removeItem(USER_STORAGE_KEY);
    setUser(null);
  }, []);

  useEffect(() => {
    const handleUnauthorized = () => setUser(null);
    window.addEventListener('safar:unauthorized', handleUnauthorized);
    return () => window.removeEventListener('safar:unauthorized', handleUnauthorized);
  }, []);

  const value = useMemo(
    () => ({
      user,
      token: user?.token || null,
      isAuthenticated: Boolean(user?.token && user?.role),
      useMocks: USE_MOCKS,
      login,
      loginAsDemoRole,
      logout,
    }),
    [user, login, loginAsDemoRole, logout]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used inside <AuthProvider>');
  }
  return ctx;
}

export function getHomeRouteForRole(role) {
  if (role === 'OPERATOR') {
    return '/operator/verify';
  }
  if (role === 'SAFETY') {
    return '/safety/map';
  }
  return '/login';
}
