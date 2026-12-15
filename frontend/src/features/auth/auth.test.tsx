import { afterEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { AuthWorkspace } from './AuthWorkspace';
import { setAccessToken } from '../../shared/api/client';

describe('Authentication UI (US1)', () => {
  afterEach(() => {
    setAccessToken(null);
    vi.restoreAllMocks();
  });

  it('registers an account with accessible labels and shows non-disclosing confirmation', async () => {
    const user = userEvent.setup();
    vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce(
      new Response(
        JSON.stringify({
          message: 'If the address is eligible, a verification link has been sent.',
        }),
        { status: 202, headers: { 'Content-Type': 'application/json' } },
      ),
    );

    render(
      <MemoryRouter initialEntries={['/register']}>
        <AuthWorkspace onAuthenticated={vi.fn()} />
      </MemoryRouter>,
    );

    await user.type(screen.getByLabelText(/email address/i), 'alice@example.com');
    await user.type(screen.getByLabelText(/^password$/i), 'correct-horse-battery-staple');
    await user.click(screen.getByRole('button', { name: /create account/i }));

    await waitFor(() => {
      expect(screen.getByRole('status')).toHaveTextContent(/verification link has been sent/i);
    });
  });

  it('validates short passwords client-side and announces error accessibly', async () => {
    const user = userEvent.setup();
    render(
      <MemoryRouter initialEntries={['/register']}>
        <AuthWorkspace onAuthenticated={vi.fn()} />
      </MemoryRouter>,
    );

    await user.type(screen.getByLabelText(/email address/i), 'alice@example.com');
    await user.type(screen.getByLabelText(/^password$/i), 'short');
    await user.click(screen.getByRole('button', { name: /create account/i }));

    expect(screen.getByRole('alert')).toHaveTextContent(/at least 12 characters/i);
  });

  it('signs in verified user and invokes authenticated callback', async () => {
    const user = userEvent.setup();
    const onAuthenticated = vi.fn();
    vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce(
      new Response(
        JSON.stringify({
          accessToken: 'jwt-token',
          expiresInSeconds: 900,
          user: {
            id: '11111111-1111-1111-1111-111111111111',
            email: 'alice@example.com',
            timeZone: 'UTC',
            emailVerifiedAt: '2026-12-15T00:00:00Z',
          },
        }),
        { status: 200, headers: { 'Content-Type': 'application/json' } },
      ),
    );

    render(
      <MemoryRouter initialEntries={['/login']}>
        <AuthWorkspace onAuthenticated={onAuthenticated} />
      </MemoryRouter>,
    );

    await user.type(screen.getByLabelText(/email address/i), 'alice@example.com');
    await user.type(screen.getByLabelText(/^password$/i), 'correct-horse-battery-staple');
    await user.click(screen.getByRole('button', { name: /sign in/i }));

    await waitFor(() => {
      expect(onAuthenticated).toHaveBeenCalledTimes(1);
    });
  });

  it('shows unavailable service state when login endpoint is unreachable', async () => {
    const user = userEvent.setup();
    vi.spyOn(globalThis, 'fetch').mockRejectedValueOnce(new Error('Network down'));

    render(
      <MemoryRouter initialEntries={['/login']}>
        <AuthWorkspace onAuthenticated={vi.fn()} />
      </MemoryRouter>,
    );

    await user.type(screen.getByLabelText(/email address/i), 'alice@example.com');
    await user.type(screen.getByLabelText(/^password$/i), 'correct-horse-battery-staple');
    await user.click(screen.getByRole('button', { name: /sign in/i }));

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent(/unable to reach the server/i);
    });
  });

  it('submits verification token and password reset confirm flows', async () => {
    const user = userEvent.setup();
    vi.spyOn(globalThis, 'fetch')
      .mockResolvedValueOnce(
        new Response(JSON.stringify({ message: 'Email address verified. You may now sign in.' }), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        }),
      )
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            message: 'If an account matches that email, reset instructions were sent.',
          }),
          { status: 202, headers: { 'Content-Type': 'application/json' } },
        ),
      );

    render(
      <MemoryRouter initialEntries={['/verify-email?token=sample-token-12345678']}>
        <AuthWorkspace onAuthenticated={vi.fn()} />
      </MemoryRouter>,
    );

    await user.click(screen.getByRole('button', { name: /verify email/i }));
    await waitFor(() => {
      expect(screen.getByRole('status')).toHaveTextContent(/email address verified/i);
    });

    await user.click(screen.getByRole('link', { name: /reset password/i }));
    await user.type(screen.getByLabelText(/email address/i), 'unknown@example.com');
    await user.click(screen.getByRole('button', { name: /send reset link/i }));

    await waitFor(() => {
      expect(screen.getByRole('status')).toHaveTextContent(/reset instructions were sent/i);
    });
  });
});
