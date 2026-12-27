import React, { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import axiosClient, { TOKEN_STORAGE_KEY, USER_STORAGE_KEY } from '../api/axiosClient';

const AuthContext = createContext(null);

export const USE_MOCKS = String(import.meta.env.VITE_USE_MOCKS ?? 'false').toLowerCase() === 'true';

const MOCK_USERS = {
  booth1:   { userId: '11111111-1111-1111-1111-111111111101', username: 'booth1',   role: 'SAFETY',   subRole: 'BOOTH' },
  police1:  { userId: '11111111-1111-1111-1111-111111111102', username: 'police1',  role: 'SAFETY',   subRole: 'POLICE' },
  hotel1:   { userId: '11111111-1111-1111-1111-111111111103', username: 'hotel1',   role: 'OPERATOR', subRole: 'HOTEL' },
  cab1:     { userId: '11111111-1111-1111-1111-111111111104', username: 'cab1',     role: 'OPERATOR', subRole: 'CAB' },
  tourist1: { userId: '11111111-1111-1111-1111-111111111105', username: 'tourist1', role: 'TOURIST',  subRole: null },
  bike1:    { userId: '11111111-1111-1111-1111-111111111106', username: 'bike1',    role: 'OPERATOR', subRole: 'BIKE' },
};

export function getHomeRouteForRole(role) {
  switch (role) {
    case 'TOURIST':
      return '/tourist/explore';
    case 'OPERATOR':
      return '/operator/verify';
    case 'SAFETY':
      return '/safety/map';
    default:
      return '/login';
  }
}

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => {
    try {
      const raw = localStorage.getItem(USER_STORAGE_KEY);
      return raw ? JSON.parse(raw) : null;
    } catch {
      return null;
    }
  });
  const [token, setToken] = useState(() => localStorage.getItem(TOKEN_STORAGE_KEY));
  const [loading, setLoading] = useState(Boolean(localStorage.getItem(TOKEN_STORAGE_KEY)) && !USE_MOCKS);

  const logout = useCallback(() => {
    localStorage.removeItem(TOKEN_STORAGE_KEY);
    localStorage.removeItem(USER_STORAGE_KEY);
    setToken(null);
    setUser(null);
  }, []);

  useEffect(() => {
    const onUnauthorized = () => logout();
    window.addEventListener('safar:unauthorized', onUnauthorized);
    return () => window.removeEventListener('safar:unauthorized', onUnauthorized);
  }, [logout]);

  useEffect(() => {
    if (!token || USE_MOCKS) {
      setLoading(false);
      return;
    }
    let active = true;
    axiosClient
      .get('/api/auth/me')
      .then((res) => {
        if (!active) return;
        setUser(res.data);
        localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(res.data));
      })
      .catch(() => {
        if (active) logout();
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [token, logout]);

  const login = useCallback(async (username, password) => {
    const cleanUser = String(username || '').trim();
    if (USE_MOCKS) {
      const mock = MOCK_USERS[cleanUser];
      if (!mock || password !== 'Safar@123') {
        throw new Error('Invalid mock credentials');
      }
      const mockToken = `mock-jwt-${mock.username}`;
      localStorage.setItem(TOKEN_STORAGE_KEY, mockToken);
      localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(mock));
      setToken(mockToken);
      setUser(mock);
      return mock;
    }

    const res = await axiosClient.post('/api/auth/login', {
      username: cleanUser,
      password,
    });
    const payload = res.data;
    const authUser = {
      userId: payload.userId,
      username: payload.username,
      role: payload.role,
      subRole: payload.subRole,
      expiresAt: payload.expiresAt,
    };
    localStorage.setItem(TOKEN_STORAGE_KEY, payload.token);
    localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(authUser));
    setToken(payload.token);
    setUser(authUser);
    return authUser;
  }, []);

  const value = useMemo(
    () => ({
      user,
      token,
      loading,
      isAuthenticated: Boolean(user && token),
      login,
      logout,
      getHomeRouteForRole,
    }),
    [user, token, loading, login, logout]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return ctx;
}
