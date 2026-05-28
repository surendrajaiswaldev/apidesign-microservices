import { userApi } from './client';
import type { UpdateProfileRequest, UserProfile } from '../types';

export async function getMyProfile(): Promise<UserProfile> {
  const res = await userApi.get<UserProfile>('/users/me');
  return res.data;
}

export async function updateMyProfile(payload: UpdateProfileRequest): Promise<UserProfile> {
  const res = await userApi.put<UserProfile>('/users/me', payload);
  return res.data;
}
