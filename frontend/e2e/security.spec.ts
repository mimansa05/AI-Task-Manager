import { expect, test } from '@playwright/test';

test.describe('Cross-cutting security and privacy boundaries', () => {
  test('never stores bearer tokens in localStorage and blocks AI calls before consent', async ({
    page,
  }) => {
    let aiCalls = 0;

    await page.route('**/api/v1/auth/refresh', async (route) => {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          accessToken: 'memory-only-jwt',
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
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          consented: false,
          disclosureVersion: '2026-12-15.v1',
          disclosureSummary: 'Disclosure summary',
          disclosedFields: ['title', 'details', 'priority', 'status', 'dueAt'],
          consentedAt: null,
          revokedAt: null,
        }),
      });
    });

    await page.route('**/api/v1/ai/recommendations/generate', async (route) => {
      aiCalls++;
      await route.fulfill({ status: 403, body: '{}' });
    });

    await page.goto('/recommendations');
    await expect(page.getByText(/recommendations require explicit consent/i)).toBeVisible();
    expect(aiCalls).toBe(0);

    const localStorageKeys = await page.evaluate(() => Object.keys(window.localStorage));
    expect(localStorageKeys).toEqual([]);
  });
});
