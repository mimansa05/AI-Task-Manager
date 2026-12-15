import { afterEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { RecommendationsPage } from './RecommendationsPage';
import { setAccessToken } from '../../shared/api/client';

describe('RecommendationsPage (US5)', () => {
  afterEach(() => {
    setAccessToken(null);
    vi.restoreAllMocks();
  });

  it('shows exact data disclosure before consent, grants consent, generates ranked tasks, and revokes', async () => {
    const user = userEvent.setup();
    setAccessToken('jwt-token');

    vi.spyOn(globalThis, 'fetch')
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            consented: false,
            disclosureVersion: '2026-12-15.v1',
            disclosureSummary:
              'Only incomplete task titles, details, priority, status, and deadlines are shared.',
            disclosedFields: ['title', 'details', 'priority', 'status', 'dueAt'],
            consentedAt: null,
            revokedAt: null,
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } },
        ),
      )
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            consented: true,
            disclosureVersion: '2026-12-15.v1',
            disclosureSummary:
              'Only incomplete task titles, details, priority, status, and deadlines are shared.',
            disclosedFields: ['title', 'details', 'priority', 'status', 'dueAt'],
            consentedAt: '2026-12-15T10:00:00Z',
            revokedAt: null,
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } },
        ),
      )
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            runId: null,
            consentDisclosureVersion: '2026-12-15.v1',
            generatedAt: null,
            resultState: 'NOT_GENERATED',
            message: null,
            items: [],
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } },
        ),
      )
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            runId: 'run-1',
            consentDisclosureVersion: '2026-12-15.v1',
            generatedAt: '2026-12-15T10:01:00Z',
            resultState: 'READY',
            message: null,
            items: [
              {
                id: 'item-1',
                taskId: 't-1',
                taskTitle: 'Finish proposal',
                taskPriority: 'HIGH',
                taskStatus: 'TO_DO',
                taskDueAt: '2026-12-16T10:00:00Z',
                rank: 1,
                reason: 'High priority task due within 24 hours.',
                dismissedAt: null,
                selectedAt: null,
              },
            ],
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } },
        ),
      )
      .mockResolvedValueOnce(new Response(null, { status: 204 }));

    render(<RecommendationsPage />);

    await waitFor(() => {
      expect(screen.getByText(/recommendations require explicit consent/i)).toBeInTheDocument();
      expect(screen.getByText(/title, details, priority, status, dueAt/i)).toBeInTheDocument();
    });

    await user.click(screen.getByRole('button', { name: /accept & enable ai recommendations/i }));
    await waitFor(() => {
      expect(screen.getByRole('button', { name: /generate recommendations/i })).toBeInTheDocument();
    });

    await user.click(screen.getByRole('button', { name: /generate recommendations/i }));
    await waitFor(() => {
      expect(screen.getByText('Finish proposal')).toBeInTheDocument();
      expect(screen.getByText(/high priority task due within 24 hours/i)).toBeInTheDocument();
    });

    await user.click(screen.getByRole('button', { name: /revoke consent/i }));
    await waitFor(() => {
      expect(screen.getByText(/recommendations require explicit consent/i)).toBeInTheDocument();
    });
  });
});
