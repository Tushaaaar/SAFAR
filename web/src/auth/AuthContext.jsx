import React, { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import axiosClient, { TOKEN_STORAGE_KEY, USER_STORAGE_KEY } from '../api/axiosClient';
import {
  getFallbackWorkspaceForUser,
  resolveHomeRouteForUser,
  resolvePersonaKey,
} from '../utils/personaWorkspaces';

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

export function getHomeRouteForRole(roleOrUser, subRole = null) {
  if (typeof roleOrUser === 'object' && roleOrUser !== null) {
    return resolveHomeRouteForUser(roleOrUser);
  }
  return resolveHomeRouteForUser({ role: roleOrUser, subRole });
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
  const [workspace, setWorkspace] = useState(() => getFallbackWorkspaceForUser(user));
  const [loading, setLoading] = useState(Boolean(localStorage.getItem(TOKEN_STORAGE_KEY)) && !USE_MOCKS);

  const applyDocumentTheme = useCallback((u, ws) => {
    if (typeof document === 'undefined') return;
    const themeKey = ws?.theme || resolvePersonaKey(u);
    document.documentElement.dataset.workspace = themeKey || 'PUBLIC';
  }, []);

  const logout = useCallback(() => {
    localStorage.removeItem(TOKEN_STORAGE_KEY);
    localStorage.removeItem(USER_STORAGE_KEY);
    setToken(null);
    setUser(null);
    setWorkspace(null);
    if (typeof document !== 'undefined') {
      document.documentElement.dataset.workspace = 'PUBLIC';
    }
  }, []);

  useEffect(() => {
    const onUnauthorized = () => logout();
    window.addEventListener('safar:unauthorized', onUnauthorized);
    return () => window.removeEventListener('safar:unauthorized', onUnauthorized);
  }, [logout]);

  const refreshWorkspace = useCallback(
    async (targetUser) => {
      if (!targetUser) return null;
      if (USE_MOCKS) {
        const fb = getFallbackWorkspaceForUser(targetUser);
        setWorkspace(fb);
        applyDocumentTheme(targetUser, fb);
        return fb;
      }
      try {
        const wsRes = await axiosClient.get('/api/workspace/bootstrap');
        setWorkspace(wsRes.data);
        applyDocumentTheme(targetUser, wsRes.data);
        return wsRes.data;
      } catch {
        const fb = getFallbackWorkspaceForUser(targetUser);
        setWorkspace(fb);
        applyDocumentTheme(targetUser, fb);
        return fb;
      }
    },
    [applyDocumentTheme]
  );

  useEffect(() => {
    if (!token || USE_MOCKS) {
      applyDocumentTheme(user, getFallbackWorkspaceForUser(user));
      setLoading(false);
      return;
    }
    let active = true;
    Promise.all([
      axiosClient.get('/api/auth/me'),
      axiosClient.get('/api/workspace/bootstrap').catch(() => null),
    ])
      .then(([meRes, wsRes]) => {
        if (!active) return;
        const me = meRes.data;
        const ws = wsRes?.data || getFallbackWorkspaceForUser(me);
        setUser(me);
        setWorkspace(ws);
        localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(me));
        applyDocumentTheme(me, ws);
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
  }, [token, logout, applyDocumentTheme]);

  const login = useCallback(
    async (username, password) => {
      const cleanUser = String(username || '').trim();
      if (USE_MOCKS) {
        const mock = MOCK_USERS[cleanUser];
        if (!mock || password !== 'Safar@123') {
          throw new Error('Invalid mock credentials');
        }
        const mockToken = `mock-jwt-${mock.username}`;
        localStorage.setItem(TOKEN_STORAGE_KEY, mockToken);
        localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(mock));
        const ws = getFallbackWorkspaceForUser(mock);
        setToken(mockToken);
        setUser(mock);
        setWorkspace(ws);
        applyDocumentTheme(mock, ws);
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
      await refreshWorkspace(authUser);
      return authUser;
    },
    [applyDocumentTheme, refreshWorkspace]
  );

  const value = useMemo(
    () => ({
      user,
      token,
      workspace: workspace || getFallbackWorkspaceForUser(user),
      persona: resolvePersonaKey(user),
      loading,
      isAuthenticated: Boolean(user && token),
      login,
      logout,
      refreshWorkspace: () => refreshWorkspace(user),
      getHomeRouteForRole,
      resolveHomeRouteForUser,
    }),
    [user, token, workspace, loading, login, logout, refreshWorkspace]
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
