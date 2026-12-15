import { afterEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { NotificationsPage } from './NotificationsPage';
import { setAccessToken } from '../../shared/api/client';

describe('NotificationsPage (US4)', () => {
  afterEach(() => {
    setAccessToken(null);
    vi.restoreAllMocks();
  });

  it('displays unread notifications and marks one read', async () => {
    const user = userEvent.setup();
    setAccessToken('jwt-token');

    vi.spyOn(globalThis, 'fetch')
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            items: [
              {
                id: 'n-1',
                taskId: 't-1',
                taskTitle: 'Submit taxes',
                kind: 'BEFORE_24_HOURS',
                scheduledAt: '2026-12-15T10:00:00Z',
                createdAt: '2026-12-15T10:00:00Z',
                readAt: null,
              },
            ],
            unreadCount: 1,
            page: 0,
            size: 30,
            totalElements: 1,
            totalPages: 1,
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } },
        ),
      )
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            id: 'n-1',
            taskId: 't-1',
            taskTitle: 'Submit taxes',
            kind: 'BEFORE_24_HOURS',
            scheduledAt: '2026-12-15T10:00:00Z',
            createdAt: '2026-12-15T10:00:00Z',
            readAt: '2026-12-15T10:05:00Z',
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } },
        ),
      );

    render(<NotificationsPage />);

    await waitFor(() => {
      expect(screen.getByText('Submit taxes')).toBeInTheDocument();
      expect(screen.getByText(/1 unread/i)).toBeInTheDocument();
    });

    await user.click(screen.getByRole('button', { name: /mark read/i }));

    await waitFor(() => {
      expect(screen.getByText(/0 unread/i)).toBeInTheDocument();
    });
  });

  it('shows empty and unavailable states cleanly', async () => {
    setAccessToken('jwt-token');
    vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce(
      new Response(
        JSON.stringify({
          items: [],
          unreadCount: 0,
          page: 0,
          size: 30,
          totalElements: 0,
          totalPages: 0,
        }),
        { status: 200, headers: { 'Content-Type': 'application/json' } },
      ),
    );

    const { rerender } = render(<NotificationsPage />);
    await waitFor(() => {
      expect(screen.getByText(/no deadline reminders yet/i)).toBeInTheDocument();
    });

    vi.spyOn(globalThis, 'fetch').mockRejectedValueOnce(new Error('Down'));
    rerender(<NotificationsPage key="retry" />);
    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent(/unable to reach the server/i);
    });
  });
});
