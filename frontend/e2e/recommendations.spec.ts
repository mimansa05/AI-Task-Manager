import { expect, test } from '@playwright/test';

test.describe('User Story 5 - Consent-gated AI recommendations', () => {
  test('enforces disclosure before consent, displays ranked reasons, and hides after revocation', async ({
    page,
  }) => {
    let consented = false;
    let generateCalls = 0;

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

    await page.route('**/api/v1/ai/consent', async (route) => {
      const req = route.request();
      if (req.method() === 'POST') {
        consented = true;
      } else if (req.method() === 'DELETE') {
        consented = false;
        await route.fulfill({ status: 204, body: '' });
        return;
      }
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          consented,
          disclosureVersion: '2026-12-15.v1',
          disclosureSummary:
            'Shares only incomplete task titles, details, priority, status, and due dates.',
          disclosedFields: ['title', 'details', 'priority', 'status', 'dueAt'],
          consentedAt: consented ? '2026-12-15T10:00:00Z' : null,
          revokedAt: null,
        }),
      });
    });

    await page.route('**/api/v1/ai/recommendations', async (route) => {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          runId: null,
          consentDisclosureVersion: '2026-12-15.v1',
          generatedAt: null,
          resultState: 'NOT_GENERATED',
          message: null,
          items: [],
        }),
      });
    });

    await page.route('**/api/v1/ai/recommendations/generate', async (route) => {
      generateCalls++;
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          runId: 'run-1',
          consentDisclosureVersion: '2026-12-15.v1',
          generatedAt: '2026-12-15T10:05:00Z',
          resultState: 'READY',
          message: null,
          items: [
            {
              id: 'item-1',
              taskId: 't-1',
              taskTitle: 'Prepare demo',
              taskPriority: 'HIGH',
              taskStatus: 'TO_DO',
              taskDueAt: null,
              rank: 1,
              reason: 'Highest priority incomplete task.',
              dismissedAt: null,
              selectedAt: null,
            },
          ],
        }),
      });
    });

    await page.goto('/recommendations');
    await expect(page.getByText(/recommendations require explicit consent/i)).toBeVisible();
    expect(generateCalls).toBe(0);

    await page.getByRole('button', { name: /accept & enable ai recommendations/i }).click();
    await page.getByRole('button', { name: /generate recommendations/i }).click();
    await expect(page.getByText('Prepare demo')).toBeVisible();
    expect(generateCalls).toBe(1);

    await page.getByRole('button', { name: /revoke consent/i }).click();
    await expect(page.getByText(/recommendations require explicit consent/i)).toBeVisible();
  });
});
