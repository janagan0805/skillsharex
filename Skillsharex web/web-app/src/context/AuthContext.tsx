import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { logoutUser } from '../api/auth';
import { setUnauthorizedHandler } from '../api/client';
import type { AuthUser } from '../types';

interface AuthContextValue {
  user: AuthUser | null;
  imageVersion: number;
  setAuthenticatedUser: (user: AuthUser) => void;
  updateUserLocal: (patch: Partial<AuthUser>, bumpImageVersion?: boolean) => void;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);
const USER_STORAGE_KEY = 'skillsharex_user';

function loadStoredUser(): AuthUser | null {
  try {
    const raw = localStorage.getItem(USER_STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as AuthUser;
    if (!parsed || typeof parsed.id !== 'number' || parsed.id <= 0) return null;
    return parsed;
  } catch {
    return null;
  }
}

export const AuthProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [user, setUser] = useState<AuthUser | null>(() => loadStoredUser());
  const [imageVersion, setImageVersion] = useState<number>(0);

  const persistUser = useCallback((next: AuthUser | null) => {
    try {
      if (next) {
        localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(next));
      } else {
        localStorage.removeItem(USER_STORAGE_KEY);
      }
    } catch {
      // ignore storage errors
    }
  }, []);

  const setAuthenticatedUser = useCallback(
    (next: AuthUser) => {
      setUser(next);
      persistUser(next);
    },
    [persistUser]
  );

  const updateUserLocal = useCallback(
    (patch: Partial<AuthUser>, bumpImageVersion = false) => {
      setUser((prev) => {
        if (!prev) return prev;
        const merged = { ...prev, ...patch };
        persistUser(merged);
        return merged;
      });
      if (bumpImageVersion) {
        setImageVersion(Date.now());
      }
    },
    [persistUser]
  );

  const clearLocalSession = useCallback(() => {
    setUser(null);
    setImageVersion(0);
    persistUser(null);
  }, [persistUser]);

  // Global HTTP 401 handler: clear local UI state so ProtectedRoute redirects to /login.
  // Auth tokens are HttpOnly cookies only — never stored in localStorage or sessionStorage.
  useEffect(() => {
    setUnauthorizedHandler(clearLocalSession);
    return () => setUnauthorizedHandler(null);
  }, [clearLocalSession]);

  const logout = useCallback(async () => {
    if (user && user.id > 0) {
      try {
        await logoutUser(user.id);
      } catch {
        // Proceed with clearing client state even if offline
      }
    }
    clearLocalSession();
  }, [user, clearLocalSession]);

  return (
    <AuthContext.Provider value={{ user, imageVersion, setAuthenticatedUser, updateUserLocal, logout }}>
      {children}
    </AuthContext.Provider>
  );
};

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
