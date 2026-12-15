import { apiRequest, setAccessToken } from '../../shared/api/client';
import type { ApiResult, AuthSession, MessageResponse, UserProfile } from '../../shared/api/types';

export function registerAccount(
  email: string,
  password: string,
  timeZone: string,
): Promise<ApiResult<MessageResponse>> {
  return apiRequest<MessageResponse>('/auth/register', {
    method: 'POST',
    body: { email, password, timeZone },
  });
}

export function verifyEmailToken(token: string): Promise<ApiResult<MessageResponse>> {
  return apiRequest<MessageResponse>('/auth/verify-email', {
    method: 'POST',
    body: { token },
  });
}

export function resendVerificationEmail(email: string): Promise<ApiResult<MessageResponse>> {
  return apiRequest<MessageResponse>('/auth/resend-verification', {
    method: 'POST',
    body: { email },
  });
}

export async function loginAccount(
  email: string,
  password: string,
): Promise<ApiResult<AuthSession>> {
  const result = await apiRequest<AuthSession>('/auth/login', {
    method: 'POST',
    body: { email, password },
  });
  if (result.ok) {
    setAccessToken(result.data.accessToken);
  }
  return result;
}

export async function logoutAccount(): Promise<ApiResult<void>> {
  const result = await apiRequest<void>('/auth/logout', { method: 'POST' });
  setAccessToken(null);
  return result;
}

export function requestPasswordReset(email: string): Promise<ApiResult<MessageResponse>> {
  return apiRequest<MessageResponse>('/auth/password-reset/request', {
    method: 'POST',
    body: { email },
  });
}

export function confirmPasswordReset(
  token: string,
  newPassword: string,
): Promise<ApiResult<MessageResponse>> {
  return apiRequest<MessageResponse>('/auth/password-reset/confirm', {
    method: 'POST',
    body: { token, newPassword },
  });
}

export function fetchCurrentUser(): Promise<ApiResult<UserProfile>> {
  return apiRequest<UserProfile>('/users/me');
}
