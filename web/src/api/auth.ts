import { authApi } from './client';
import type { AuthRequest, AuthResponse } from '../types';

export async function register(payload: AuthRequest): Promise<AuthResponse> {
  const res = await authApi.post<AuthResponse>('/auth/register', payload);
  return res.data;
}

export async function login(payload: AuthRequest): Promise<AuthResponse> {
  const res = await authApi.post<AuthResponse>('/auth/login', payload);
  return res.data;
}

// Server-side refresh helper (uses the standard client). The token-rotation
// path used inside the response interceptor lives in client.ts as `rawRefresh`.
export async function refresh(refreshToken: string): Promise<AuthResponse> {
  const res = await authApi.post<AuthResponse>('/auth/refresh', { refreshToken });
  return res.data;
}

// There is no /auth/logout on the backend yet (refresh tokens are rotated
// server-side and expire naturally). Client logout = drop local state.
export function logout(): void {
  /* no-op; AuthContext handles state cleanup */
}
