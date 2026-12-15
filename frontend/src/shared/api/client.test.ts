import { afterEach, describe, expect, it, vi } from 'vitest';
import { apiRequest, getAccessToken, setAccessToken } from './client';

describe('typed API client', () => {
  afterEach(() => {
    setAccessToken(null);
    vi.restoreAllMocks();
  });

  it('keeps access token in memory only and parses RFC 9457 Problem Details', async () => {
    setAccessToken('initial-token');
    expect(localStorage.length).toBe(0);

    const fetchMock = vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce(
      new Response(
        JSON.stringify({
          type: 'https://ai-task-manager.local/problems/validation_error',
          title: 'Bad Request',
          status: 400,
          detail: 'Request validation failed.',
          code: 'VALIDATION_ERROR',
          correlationId: 'corr-1',
          errors: { title: 'must not be blank' },
        }),
        { status: 400, headers: { 'Content-Type': 'application/problem+json' } },
      ),
    );

    const result = await apiRequest('/tasks', { method: 'POST', body: { title: '' } });
    expect(fetchMock).toHaveBeenCalledWith(
      '/api/v1/tasks',
      expect.objectContaining({
        method: 'POST',
        credentials: 'include',
        headers: expect.objectContaining({ Authorization: 'Bearer initial-token' }),
      }),
    );
    expect(result.ok).toBe(false);
    if (!result.ok) {
      expect(result.error.code).toBe('VALIDATION_ERROR');
      expect(result.error.errors?.title).toBe('must not be blank');
    }
  });

  it('refreshes once on 401 and retries original request', async () => {
    setAccessToken('expired-token');

    vi.spyOn(globalThis, 'fetch')
      .mockResolvedValueOnce(new Response('{}', { status: 401 }))
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            accessToken: 'fresh-token',
            expiresInSeconds: 900,
            user: {
              id: 'u-1',
              email: 'user@example.com',
              timeZone: 'UTC',
              emailVerifiedAt: '2026-12-15T00:00:00Z',
            },
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } },
        ),
      )
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({ items: [], page: 0, size: 50, totalElements: 0, totalPages: 0 }),
          {
            status: 200,
            headers: { 'Content-Type': 'application/json' },
          },
        ),
      );

    const result = await apiRequest<{ items: unknown[] }>('/tasks');
    expect(result.ok).toBe(true);
    expect(getAccessToken()).toBe('fresh-token');
  });
});
