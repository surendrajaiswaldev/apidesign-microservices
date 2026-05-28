import {
  createContext,
  ReactNode,
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
} from 'react';
import { jwtDecode } from 'jwt-decode';
import * as authApi from '../api/auth';
import { configureAuthHooks, rawRefresh } from '../api/client';
import type { AuthUser } from '../types';

/**
 * Storage strategy for tokens:
 *  - accessToken: kept ONLY in React state (memory). Never localStorage to
 *    minimize XSS exposure: if an attacker can run JS in this origin they can
 *    already do anything, but at least the access token isn't sitting in
 *    persistent storage waiting to be exfiltrated.
 *  - refreshToken: localStorage. ACCEPTABLE for a learning project. In
 *    production, this should be an httpOnly + Secure + SameSite=Strict cookie
 *    set by the auth-service, so JS can never read it.
 */
const REFRESH_KEY = 'apidesign.refreshToken';

interface JwtClaims {
  sub?: string;          // subject (usually authUserId as string)
  authUserId?: number;
  email?: string;
  roles?: string[];
  exp?: number;
  iat?: number;
}

export interface AuthContextValue {
  user: AuthUser | null;
  accessToken: string | null;
  isAuthenticated: boolean;
  isBootstrapping: boolean;
  login: (email: string, password: string) => Promise<void>;
  register: (email: string, password: string) => Promise<void>;
  logout: () => void;
  refresh: () => Promise<void>;
}

export const AuthContext = createContext<AuthContextValue | undefined>(undefined);

function decodeUser(token: string): AuthUser | null {
  try {
    const claims = jwtDecode<JwtClaims>(token);
    const authUserId =
      claims.authUserId ?? (claims.sub ? Number(claims.sub) : NaN);
    if (!authUserId || Number.isNaN(authUserId)) return null;
    return {
      authUserId,
      email: claims.email ?? '',
      roles: claims.roles ?? [],
    };
  } catch {
    return null;
  }
}

export function AuthProvider({ children }: { children: ReactNode }): JSX.Element {
  const [accessToken, setAccessToken] = useState<string | null>(null);
  const [user, setUser] = useState<AuthUser | null>(null);
  const [isBootstrapping, setIsBootstrapping] = useState<boolean>(true);

  // Keep a ref to the latest accessToken so interceptors (which capture the
  // initial closure) always see the current value.
  const accessTokenRef = useRef<string | null>(null);
  accessTokenRef.current = accessToken;

  const applyAuth = useCallback((newAccess: string, newRefresh: string) => {
    localStorage.setItem(REFRESH_KEY, newRefresh);
    setAccessToken(newAccess);
    setUser(decodeUser(newAccess));
  }, []);

  const clearAuth = useCallback(() => {
    localStorage.removeItem(REFRESH_KEY);
    setAccessToken(null);
    setUser(null);
  }, []);

  const login = useCallback(
    async (email: string, password: string) => {
      const res = await authApi.login({ email, password });
      applyAuth(res.accessToken, res.refreshToken);
    },
    [applyAuth],
  );

  const register = useCallback(
    async (email: string, password: string) => {
      const res = await authApi.register({ email, password });
      applyAuth(res.accessToken, res.refreshToken);
    },
    [applyAuth],
  );

  const logout = useCallback(() => {
    clearAuth();
  }, [clearAuth]);

  // Public refresh: callable from UI (rare). The interceptor uses the hook
  // wired through configureAuthHooks() below.
  const refresh = useCallback(async () => {
    const stored = localStorage.getItem(REFRESH_KEY);
    if (!stored) {
      clearAuth();
      return;
    }
    const res = await rawRefresh(stored);
    if (!res) {
      clearAuth();
      return;
    }
    applyAuth(res.accessToken, res.refreshToken);
  }, [applyAuth, clearAuth]);

  // Wire the axios interceptors to this provider's auth state.
  // This effect must run before any API calls; it's idempotent so reruns are safe.
  useEffect(() => {
    configureAuthHooks({
      getAccessToken: () => accessTokenRef.current,
      refresh: async () => {
        const stored = localStorage.getItem(REFRESH_KEY);
        if (!stored) return null;
        const res = await rawRefresh(stored);
        if (!res) {
          clearAuth();
          return null;
        }
        applyAuth(res.accessToken, res.refreshToken);
        return res.accessToken;
      },
      onAuthExpired: () => {
        clearAuth();
      },
    });
  }, [applyAuth, clearAuth]);

  // Bootstrap: on app load, if we have a refresh token, try to mint an access token.
  useEffect(() => {
    let cancelled = false;
    (async () => {
      const stored = localStorage.getItem(REFRESH_KEY);
      if (!stored) {
        if (!cancelled) setIsBootstrapping(false);
        return;
      }
      const res = await rawRefresh(stored);
      if (cancelled) return;
      if (res) {
        applyAuth(res.accessToken, res.refreshToken);
      } else {
        clearAuth();
      }
      setIsBootstrapping(false);
    })();
    return () => {
      cancelled = true;
    };
  }, [applyAuth, clearAuth]);

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      accessToken,
      isAuthenticated: Boolean(accessToken && user),
      isBootstrapping,
      login,
      register,
      logout,
      refresh,
    }),
    [user, accessToken, isBootstrapping, login, register, logout, refresh],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
