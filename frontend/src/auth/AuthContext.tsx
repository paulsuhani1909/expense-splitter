import { createContext, useContext, useSyncExternalStore, type ReactNode } from 'react';
import { apiFetch, endSessionOnServer } from '../api/client';
import { getTokens, setTokens, subscribeTokens } from '../api/tokenStore';
import { useMe } from '../api/hooks';
import type { User } from '../api/types';

interface AuthContextValue {
  isAuthenticated: boolean;
  user: User | undefined;
  isLoadingUser: boolean;
  logout: () => void;
  /** Ends every session on every device, then logs out here too. */
  logoutEverywhere: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const tokens = useSyncExternalStore(subscribeTokens, getTokens);
  const isAuthenticated = tokens !== null;
  const me = useMe(isAuthenticated);

  function logout() {
    const current = getTokens();
    setTokens(null);
    if (current) void endSessionOnServer(current.refreshToken);
  }

  async function logoutEverywhere() {
    await apiFetch<void>('/users/me/logout-all', { method: 'POST' });
    setTokens(null);
  }

  return (
    <AuthContext.Provider value={{ isAuthenticated, user: me.data, isLoadingUser: me.isLoading, logout, logoutEverywhere }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used within AuthProvider');
  return ctx;
}
