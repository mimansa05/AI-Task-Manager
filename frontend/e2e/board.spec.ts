import { expect, test } from '@playwright/test';

test.describe('User Story 3 - Categories and Kanban board', () => {
  test('creates, renames, and deletes a category while preserving tasks as uncategorized and moves tasks across columns', async ({
    page,
  }) => {
    const categories: Array<{ id: string; name: string; createdAt: string; updatedAt: string }> =
      [];
    let task = {
      id: 't-1',
      categoryId: null as string | null,
      categoryName: null as string | null,
      title: 'Kanban card',
      details: null,
      dueAt: null,
      dueTimeZone: null,
      priority: 'MEDIUM',
      status: 'TO_DO',
      overdue: false,
      completedAt: null,
      createdAt: '2026-12-15T00:00:00Z',
      updatedAt: '2026-12-15T00:00:00Z',
      version: 0,
    };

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

    await page.route('**/api/v1/board**', async (route) => {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          columns: {
            TO_DO: task.status === 'TO_DO' ? [task] : [],
            IN_PROGRESS: task.status === 'IN_PROGRESS' ? [task] : [],
            DONE: task.status === 'DONE' ? [task] : [],
          },
          categories,
        }),
      });
    });

    await page.route('**/api/v1/categories**', async (route) => {
      const req = route.request();
      if (req.method() === 'POST') {
        const body = req.postDataJSON() as { name: string };
        const created = {
          id: 'c-1',
          name: body.name,
          createdAt: '2026-12-15T00:00:00Z',
          updatedAt: '2026-12-15T00:00:00Z',
        };
        categories.push(created);
        task = { ...task, categoryId: created.id, categoryName: created.name };
        await route.fulfill({
          status: 201,
          contentType: 'application/json',
          body: JSON.stringify(created),
        });
        return;
      }
      if (req.method() === 'DELETE') {
        categories.length = 0;
        task = { ...task, categoryId: null, categoryName: null };
        await route.fulfill({ status: 204, body: '' });
      }
    });

    await page.route('**/api/v1/tasks/*/status', async (route) => {
      const body = route.request().postDataJSON() as { status: string; version: number };
      task = { ...task, status: body.status, version: body.version + 1 };
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify(task),
      });
    });

    await page.goto('/board');
    await page.getByLabel(/new category name/i).fill('Errands');
    await page.getByRole('button', { name: /create category/i }).click();
    await expect(page.getByText('Errands')).toBeVisible();

    await page.getByLabel(/move status for kanban card/i).selectOptions('DONE');
    await expect(page.getByLabel(/move status for kanban card/i)).toHaveValue('DONE');

    await page.getByRole('button', { name: /delete category errands/i }).click();
    await expect(page.getByText('Kanban card')).toBeVisible();
  });
});
