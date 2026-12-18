import { createContext, useContext, useEffect, useState, useSyncExternalStore, type ReactNode } from 'react';
import { apiFetch, endSessionOnServer, refreshAccessToken } from '../api/client';
import { getTokens, hasSessionHint, setTokens, subscribeTokens } from '../api/tokenStore';
import { useMe } from '../api/hooks';
import type { User } from '../api/types';

interface AuthContextValue {
  isAuthenticated: boolean;
  user: User | undefined;
  isLoadingUser: boolean;
  /** True while we check whether this browser still has a valid session (page just opened). */
  isRestoring: boolean;
  logout: () => void;
  /** Ends every session on every device, then logs out here too. */
  logoutEverywhere: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const tokens = useSyncExternalStore(subscribeTokens, getTokens);
  const isAuthenticated = tokens !== null;
  const me = useMe(isAuthenticated);
  // Only wait if this browser has signed in before; otherwise there is no cookie to try.
  const [isRestoring, setIsRestoring] = useState(() => getTokens() === null && hasSessionHint());

  useEffect(() => {
    if (!isRestoring) return;
    let cancelled = false;
    (async () => {
      let ok = await refreshAccessToken();
      if (!ok && !getTokens()) {
        // Two tabs opening at once can race for the same cookie; the other tab's reply has set a new one by now.
        await new Promise((r) => setTimeout(r, 400));
        ok = await refreshAccessToken();
      }
      if (!cancelled) setIsRestoring(false);
    })();
    return () => {
      cancelled = true;
    };
  }, [isRestoring]);

  function logout() {
    setTokens(null);
    void endSessionOnServer();
  }

  async function logoutEverywhere() {
    await apiFetch<void>('/users/me/logout-all', { method: 'POST' });
    setTokens(null);
  }

  return (
    <AuthContext.Provider value={{ isAuthenticated, user: me.data, isLoadingUser: me.isLoading, isRestoring, logout, logoutEverywhere }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used within AuthProvider');
  return ctx;
}
