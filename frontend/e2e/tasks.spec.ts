import { expect, test } from '@playwright/test';

test.describe('User Story 2 - Personal task CRUD and isolation', () => {
  test('creates, edits, displays overdue state, and deletes a task', async ({ page }) => {
    const tasks: Array<Record<string, unknown>> = [];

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

    await page.route('**/api/v1/categories', async (route) => {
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

    await page.route('**/api/v1/tasks**', async (route) => {
      const req = route.request();
      if (req.method() === 'GET') {
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({
            items: tasks,
            page: 0,
            size: 50,
            totalElements: tasks.length,
            totalPages: 1,
          }),
        });
        return;
      }
      if (req.method() === 'POST') {
        const body = req.postDataJSON() as Record<string, unknown>;
        const created = {
          id: 'task-1',
          categoryId: null,
          categoryName: null,
          title: body.title,
          details: body.details ?? null,
          dueAt: body.dueAt ?? null,
          dueTimeZone: body.dueTimeZone ?? null,
          priority: body.priority ?? 'MEDIUM',
          status: body.status ?? 'TO_DO',
          overdue: true,
          completedAt: null,
          createdAt: '2026-12-15T00:00:00Z',
          updatedAt: '2026-12-15T00:00:00Z',
          version: 0,
        };
        tasks.push(created);
        await route.fulfill({
          status: 201,
          contentType: 'application/json',
          body: JSON.stringify(created),
        });
        return;
      }
      if (req.method() === 'PATCH') {
        const body = req.postDataJSON() as Record<string, unknown>;
        tasks[0] = { ...tasks[0], title: body.title ?? tasks[0].title, version: 1 };
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify(tasks[0]),
        });
        return;
      }
      if (req.method() === 'DELETE') {
        tasks.length = 0;
        await route.fulfill({ status: 204, body: '' });
      }
    });

    await page.goto('/tasks');
    await page.getByLabel(/task title/i).fill('Prepare sprint review');
    await page.getByRole('button', { name: /add task/i }).click();
    await expect(page.getByText('Prepare sprint review')).toBeVisible();
    await expect(page.getByText(/overdue/i)).toBeVisible();

    await page.getByRole('button', { name: /edit/i }).click();
    await page.getByLabel(/edit title/i).fill('Prepare sprint review v2');
    await page.getByRole('button', { name: /save changes/i }).click();
    await expect(page.getByText('Prepare sprint review v2')).toBeVisible();

    await page.getByRole('button', { name: /delete/i }).click();
    await expect(page.getByText(/no tasks yet/i)).toBeVisible();
  });
});
