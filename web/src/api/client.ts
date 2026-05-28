import axios, {
  AxiosError,
  AxiosInstance,
  AxiosRequestConfig,
  InternalAxiosRequestConfig,
} from 'axios';
import { v4 as uuidv4 } from 'uuid';
import type { AuthResponse, ProblemDetail } from '../types';

/**
 * Thrown when a 401 response could not be recovered via refresh.
 * AuthContext catches this to force a logout + redirect to /login.
 */
export class AuthExpiredError extends Error {
  constructor(message = 'Authentication expired') {
    super(message);
    this.name = 'AuthExpiredError';
  }
}

// --- shared auth state, set by AuthContext on mount ---
// We use module-level state (rather than React state passed through every call)
// because axios interceptors run outside the React tree.
type TokenGetter = () => string | null;
type RefreshFn = () => Promise<string | null>; // returns new accessToken or null on failure
type LogoutFn = () => void;

let getAccessToken: TokenGetter = () => null;
let doRefresh: RefreshFn = async () => null;
let onAuthExpired: LogoutFn = () => {};

export function configureAuthHooks(hooks: {
  getAccessToken: TokenGetter;
  refresh: RefreshFn;
  onAuthExpired: LogoutFn;
}): void {
  getAccessToken = hooks.getAccessToken;
  doRefresh = hooks.refresh;
  onAuthExpired = hooks.onAuthExpired;
}

// Extend AxiosRequestConfig with our retry flag.
interface RetryableRequestConfig extends AxiosRequestConfig {
  _retry?: boolean;
}

/**
 * Creates a configured Axios instance pointed at a single service base URL.
 * - Adds Bearer token (if available) on every request.
 * - Adds X-Correlation-Id (UUID v4) for traceability across services.
 * - On 401, attempts ONE refresh, then retries the original request.
 *   If refresh fails, calls onAuthExpired() and throws AuthExpiredError.
 */
export function createClient(baseURL: string): AxiosInstance {
  const instance = axios.create({
    baseURL,
    withCredentials: false,
    headers: { 'Content-Type': 'application/json' },
  });

  instance.interceptors.request.use((config: InternalAxiosRequestConfig) => {
    const token = getAccessToken();
    if (token) {
      config.headers.set('Authorization', `Bearer ${token}`);
    }
    config.headers.set('X-Correlation-Id', uuidv4());
    return config;
  });

  instance.interceptors.response.use(
    (response) => response,
    async (error: AxiosError<ProblemDetail>) => {
      const original = error.config as RetryableRequestConfig | undefined;
      const status = error.response?.status;

      // Only attempt refresh on 401, and only once per request.
      if (status === 401 && original && !original._retry) {
        original._retry = true;
        const newToken = await doRefresh();
        if (newToken) {
          // Replay with the new token. The request interceptor will pick it up
          // since getAccessToken() now returns the fresh value.
          return instance(original);
        }
        onAuthExpired();
        return Promise.reject(new AuthExpiredError());
      }

      return Promise.reject(error);
    },
  );

  return instance;
}

// --- preconfigured clients for each service ---
const AUTH_URL = import.meta.env.VITE_AUTH_URL ?? 'http://localhost:8081';
const USER_URL = import.meta.env.VITE_USER_URL ?? 'http://localhost:8082';
const PRODUCT_URL = import.meta.env.VITE_PRODUCT_URL ?? 'http://localhost:8083';
const ORDER_URL = import.meta.env.VITE_ORDER_URL ?? 'http://localhost:8084';

export const authApi = createClient(AUTH_URL);
export const userApi = createClient(USER_URL);
export const productApi = createClient(PRODUCT_URL);
export const orderApi = createClient(ORDER_URL);

/**
 * Extracts a user-facing error message from an axios error.
 * Prefers RFC 7807 ProblemDetail { title, detail } when present.
 */
export function extractErrorMessage(err: unknown, fallback = 'Something went wrong'): string {
  if (axios.isAxiosError(err)) {
    const data = err.response?.data as ProblemDetail | undefined;
    if (data && typeof data === 'object') {
      const title = data.title;
      const detail = data.detail;
      if (title && detail) return `${title}: ${detail}`;
      if (detail) return detail;
      if (title) return title;
    }
    if (err.message) return err.message;
  }
  if (err instanceof Error) return err.message;
  return fallback;
}

/** Helper that gives `/auth/refresh` a clean instance bypassing the 401 interceptor. */
export async function rawRefresh(refreshToken: string): Promise<AuthResponse | null> {
  try {
    const res = await axios.post<AuthResponse>(
      `${AUTH_URL}/auth/refresh`,
      { refreshToken },
      { headers: { 'Content-Type': 'application/json', 'X-Correlation-Id': uuidv4() } },
    );
    return res.data;
  } catch {
    return null;
  }
}
