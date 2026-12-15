import { afterEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { AnalyticsPage } from './AnalyticsPage';
import { setAccessToken } from '../../shared/api/client';

describe('AnalyticsPage (US6)', () => {
  afterEach(() => {
    setAccessToken(null);
    vi.restoreAllMocks();
  });

  it('loads default 30-day metrics, supports date range update, and handles unavailable completion rate', async () => {
    const user = userEvent.setup();
    setAccessToken('jwt-token');

    vi.spyOn(globalThis, 'fetch')
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            from: '2026-11-16',
            to: '2026-12-15',
            timeZone: 'UTC',
            tasksCreated: 0,
            tasksCompleted: 0,
            tasksDueInRange: 0,
            tasksDueCompletedByEnd: 0,
            completionRate: null,
            completionRateAvailable: false,
            overdueTasks: 0,
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } },
        ),
      )
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            from: '2026-12-01',
            to: '2026-12-15',
            timeZone: 'UTC',
            tasksCreated: 5,
            tasksCompleted: 3,
            tasksDueInRange: 4,
            tasksDueCompletedByEnd: 3,
            completionRate: 75.0,
            completionRateAvailable: true,
            overdueTasks: 1,
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } },
        ),
      );

    render(<AnalyticsPage userTimeZone="UTC" />);

    await waitFor(() => {
      expect(screen.getByLabelText(/tasks created/i)).toHaveTextContent('0');
      expect(screen.getByLabelText(/completion rate/i)).toHaveTextContent(/unavailable/i);
      expect(screen.getByText(/no task activity in the selected range/i)).toBeInTheDocument();
    });

    await user.clear(screen.getByLabelText(/from date/i));
    await user.type(screen.getByLabelText(/from date/i), '2026-12-01');
    await user.click(screen.getByRole('button', { name: /apply range/i }));

    await waitFor(() => {
      expect(screen.getByLabelText(/tasks created/i)).toHaveTextContent('5');
      expect(screen.getByLabelText(/tasks completed/i)).toHaveTextContent('3');
      expect(screen.getByLabelText(/completion rate/i)).toHaveTextContent('75%');
      expect(screen.getByLabelText(/overdue tasks/i)).toHaveTextContent('1');
    });
  });

  it('displays error banner when analytics request fails', async () => {
    setAccessToken('jwt-token');
    vi.spyOn(globalThis, 'fetch').mockRejectedValueOnce(new Error('Down'));

    render(<AnalyticsPage userTimeZone="UTC" />);

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent(/unable to reach the server/i);
    });
  });
});
