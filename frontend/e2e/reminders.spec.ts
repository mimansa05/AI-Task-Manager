import { expect, test } from '@playwright/test';

test.describe('User Story 4 - Deadline notifications', () => {
  test('displays scheduled reminders and marks them read', async ({ page }) => {
    let readAt: string | null = null;

    await page.route('**/api/v1/auth/refresh', async (route) => {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          accessToken: 'e2e-token',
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

    await page.route('**/api/v1/notifications', async (route) => {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          items: [
            {
              id: 'n-1',
              taskId: 't-1',
              taskTitle: 'Renew license',
              kind: 'BEFORE_24_HOURS',
              scheduledAt: '2026-12-16T09:00:00Z',
              createdAt: '2026-12-15T09:00:00Z',
              readAt,
            },
          ],
          unreadCount: readAt ? 0 : 1,
          page: 0,
          size: 30,
          totalElements: 1,
          totalPages: 1,
        }),
      });
    });

    await page.route('**/api/v1/notifications/n-1/read', async (route) => {
      readAt = '2026-12-15T09:05:00Z';
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          id: 'n-1',
          taskId: 't-1',
          taskTitle: 'Renew license',
          kind: 'BEFORE_24_HOURS',
          scheduledAt: '2026-12-16T09:00:00Z',
          createdAt: '2026-12-15T09:00:00Z',
          readAt,
        }),
      });
    });

    await page.goto('/notifications');
    await expect(page.getByText('Renew license')).toBeVisible();
    await expect(page.getByText(/1 unread/i)).toBeVisible();

    await page.getByRole('button', { name: /mark read/i }).click();
    await expect(page.getByText(/0 unread/i)).toBeVisible();
  });
});
