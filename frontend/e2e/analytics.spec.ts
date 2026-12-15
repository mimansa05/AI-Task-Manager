import { expect, test } from '@playwright/test';

test.describe('User Story 6 - Productivity analytics', () => {
  test('renders default 30-day metrics and updates when date range changes', async ({ page }) => {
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

    await page.route('**/api/v1/analytics/summary**', async (route) => {
      const url = new URL(route.request().url());
      const from = url.searchParams.get('from');
      if (from === '2026-12-01') {
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({
            from: '2026-12-01',
            to: '2026-12-15',
            timeZone: 'UTC',
            tasksCreated: 4,
            tasksCompleted: 2,
            tasksDueInRange: 4,
            tasksDueCompletedByEnd: 2,
            completionRate: 50.0,
            completionRateAvailable: true,
            overdueTasks: 1,
          }),
        });
        return;
      }
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          from: '2026-11-16',
          to: '2026-12-15',
          timeZone: 'UTC',
          tasksCreated: 6,
          tasksCompleted: 3,
          tasksDueInRange: 5,
          tasksDueCompletedByEnd: 3,
          completionRate: 60.0,
          completionRateAvailable: true,
          overdueTasks: 2,
        }),
      });
    });

    await page.goto('/analytics');
    await expect(page.getByLabel(/completion rate/i)).toContainText('60%');
    await expect(page.getByLabel(/overdue tasks/i)).toContainText('2');

    await page.getByLabel(/from date/i).fill('2026-12-01');
    await page.getByRole('button', { name: /apply range/i }).click();
    await expect(page.getByLabel(/completion rate/i)).toContainText('50%');
    await expect(page.getByLabel(/overdue tasks/i)).toContainText('1');
  });
});
