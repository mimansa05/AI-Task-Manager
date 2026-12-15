import type { ApiProblemError, ApiResult, AuthSession } from './types';

const API_BASE = '/api/v1';

// Short-lived JWT access token is held exclusively in memory (never localStorage/sessionStorage).
let inMemoryAccessToken: string | null = null;
let refreshPromise: Promise<AuthSession | null> | null = null;
let onUnauthorizedHandler: (() => void) | null = null;

export function setAccessToken(token: string | null): void {
  inMemoryAccessToken = token;
}

export function getAccessToken(): string | null {
  return inMemoryAccessToken;
}

export function setUnauthorizedHandler(handler: (() => void) | null): void {
  onUnauthorizedHandler = handler;
}

export interface RequestOptions {
  method?: 'GET' | 'POST' | 'PATCH' | 'DELETE';
  body?: unknown;
  skipAuthRefresh?: boolean;
  signal?: AbortSignal;
}

export async function apiRequest<T>(
  path: string,
  options: RequestOptions = {},
): Promise<ApiResult<T>> {
  const response = await executeFetch(path, options);
  if (response === null) {
    return {
      ok: false,
      error: {
        title: 'Service unavailable',
        status: 0,
        detail: 'Unable to reach the server. Please check your connection and try again.',
        code: 'NETWORK_UNAVAILABLE',
      },
    };
  }

  if (response.status === 401 && !options.skipAuthRefresh && !isAuthPublicRoute(path)) {
    const refreshed = await refreshAccessSession();
    if (refreshed) {
      const retried = await executeFetch(path, { ...options, skipAuthRefresh: true });
      if (retried === null) {
        return {
          ok: false,
          error: {
            title: 'Service unavailable',
            status: 0,
            detail: 'Unable to reach the server. Please check your connection and try again.',
            code: 'NETWORK_UNAVAILABLE',
          },
        };
      }
      return parseResponse<T>(retried);
    }
    inMemoryAccessToken = null;
    onUnauthorizedHandler?.();
  }

  return parseResponse<T>(response);
}

export async function refreshAccessSession(): Promise<AuthSession | null> {
  if (refreshPromise) {
    return refreshPromise;
  }
  refreshPromise = (async () => {
    try {
      const res = await fetch(`${API_BASE}/auth/refresh`, {
        method: 'POST',
        credentials: 'include',
        headers: { Accept: 'application/json, application/problem+json' },
      });
      if (!res.ok) {
        return null;
      }
      const session = (await res.json()) as AuthSession;
      inMemoryAccessToken = session.accessToken;
      return session;
    } catch {
      return null;
    } finally {
      refreshPromise = null;
    }
  })();
  return refreshPromise;
}

async function executeFetch(path: string, options: RequestOptions): Promise<Response | null> {
  const headers: Record<string, string> = {
    Accept: 'application/json, application/problem+json',
  };
  if (options.body !== undefined) {
    headers['Content-Type'] = 'application/json';
  }
  if (inMemoryAccessToken) {
    headers.Authorization = `Bearer ${inMemoryAccessToken}`;
  }
  try {
    return await fetch(`${API_BASE}${path}`, {
      method: options.method ?? 'GET',
      credentials: 'include',
      headers,
      body: options.body !== undefined ? JSON.stringify(options.body) : undefined,
      signal: options.signal,
    });
  } catch {
    return null;
  }
}

async function parseResponse<T>(response: Response): Promise<ApiResult<T>> {
  if (response.ok) {
    if (response.status === 204) {
      return { ok: true, data: undefined as T };
    }
    const text = await response.text();
    if (!text) {
      return { ok: true, data: undefined as T };
    }
    return { ok: true, data: JSON.parse(text) as T };
  }

  const fallbackDetail =
    response.status === 502 || response.status === 503 || response.status === 504
      ? 'Backend service is unavailable. Ensure the backend server is running and try again.'
      : `The request could not be completed (HTTP ${response.status}).`;

  const fallback: ApiProblemError = {
    title: response.statusText || 'Request failed',
    status: response.status,
    detail: fallbackDetail,
    code: 'HTTP_' + response.status,
  };

  try {
    const text = await response.text();
    if (!text) {
      return { ok: false, error: fallback };
    }
    const body = JSON.parse(text) as Partial<ApiProblemError>;
    return {
      ok: false,
      error: {
        type: body.type,
        title: body.title ?? fallback.title,
        status: body.status ?? response.status,
        detail: body.detail ?? fallback.detail,
        instance: body.instance,
        code: body.code ?? fallback.code,
        correlationId: body.correlationId,
        errors: body.errors,
      },
    };
  } catch {
    return { ok: false, error: fallback };
  }
}

function isAuthPublicRoute(path: string): boolean {
  return (
    path.startsWith('/auth/login') ||
    path.startsWith('/auth/register') ||
    path.startsWith('/auth/verify-email') ||
    path.startsWith('/auth/resend-verification') ||
    path.startsWith('/auth/refresh') ||
    path.startsWith('/auth/password-reset')
  );
}
