import { expect, test } from '@playwright/test';

test.describe('User Story 1 - Account registration, verification, sign-in, and reset', () => {
  test('renders non-enumerating registration and password-reset flows and blocks unauthenticated tasks', async ({
    page,
  }) => {
    await page.route('**/api/v1/auth/refresh', async (route) => {
      await route.fulfill({
        status: 401,
        contentType: 'application/problem+json',
        body: JSON.stringify({
          title: 'Unauthorized',
          status: 401,
          detail: 'Refresh cookie missing.',
          code: 'AUTHENTICATION_REQUIRED',
        }),
      });
    });

    await page.route('**/api/v1/auth/register', async (route) => {
      await route.fulfill({
        status: 202,
        contentType: 'application/json',
        body: JSON.stringify({
          message: 'If the address is eligible, a verification link has been sent.',
        }),
      });
    });

    await page.route('**/api/v1/auth/verify-email', async (route) => {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({ message: 'Email address verified. You may now sign in.' }),
      });
    });

    await page.route('**/api/v1/auth/login', async (route) => {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          accessToken: 'e2e-access-token',
          expiresInSeconds: 900,
          user: {
            id: '11111111-1111-1111-1111-111111111111',
            email: 'alice@example.com',
            timeZone: 'UTC',
            emailVerifiedAt: '2026-12-15T00:00:00Z',
          },
        }),
      });
    });

    await page.route('**/api/v1/tasks**', async (route) => {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({ items: [], page: 0, size: 50, totalElements: 0, totalPages: 0 }),
      });
    });

    await page.route('**/api/v1/categories**', async (route) => {
      await route.fulfill({ status: 200, contentType: 'application/json', body: '[]' });
    });

    await page.route('**/api/v1/notifications**', async (route) => {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          items: [],
          unreadCount: 0,
          page: 0,
          size: 30,
          totalElements: 0,
          totalPages: 0,
        }),
      });
    });

    await page.route('**/api/v1/auth/password-reset/request', async (route) => {
      await route.fulfill({
        status: 202,
        contentType: 'application/json',
        body: JSON.stringify({
          message: 'If an account matches that email, reset instructions were sent.',
        }),
      });
    });

    await page.route('**/api/v1/auth/password-reset/confirm', async (route) => {
      const payload = route.request().postDataJSON() as { token: string };
      if (payload.token === 'expired-or-reused-token') {
        await route.fulfill({
          status: 400,
          contentType: 'application/problem+json',
          body: JSON.stringify({
            title: 'Bad Request',
            status: 400,
            detail: 'Password reset link is invalid or expired. Request a new link.',
            code: 'INVALID_OR_EXPIRED_TOKEN',
          }),
        });
        return;
      }
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          message: 'Password updated. Please sign in with your new password.',
        }),
      });
    });

    await page.route('**/api/v1/auth/logout', async (route) => {
      await route.fulfill({ status: 204, body: '' });
    });

    await page.goto('/tasks');
    await expect(page.getByRole('heading', { name: /sign in/i })).toBeVisible();

    await page.getByRole('link', { name: /create account/i }).click();
    await page.getByLabel(/email address/i).fill('alice@example.com');
    await page.getByLabel(/^password$/i).fill('correct-horse-battery-staple');
    await page.getByRole('button', { name: /create account/i }).click();
    await expect(page.getByRole('status')).toContainText(/verification link has been sent/i);

    await page.goto('/verify-email?token=valid-verification-token-1234');
    await page.getByRole('button', { name: /verify email/i }).click();
    await expect(page.getByRole('status')).toContainText(/email address verified/i);

    await page.getByRole('link', { name: /sign in/i }).click();
    await page.getByLabel(/email address/i).fill('alice@example.com');
    await page.getByLabel(/^password$/i).fill('correct-horse-battery-staple');
    await page.getByRole('button', { name: /sign in/i }).click();
    await expect(page.getByRole('button', { name: /sign out/i })).toBeVisible();

    await page.getByRole('button', { name: /sign out/i }).click();
    await expect(page.getByRole('heading', { name: /sign in/i })).toBeVisible();

    await page.goto('/reset-password?token=expired-or-reused-token');
    await page.getByLabel(/new password/i).fill('new-correct-horse-battery');
    await page.getByRole('button', { name: /update password/i }).click();
    await expect(page.getByRole('alert')).toContainText(/invalid or expired/i);
  });
});
