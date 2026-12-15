import { afterEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { TasksPage } from './TasksPage';
import { setAccessToken } from '../../shared/api/client';

describe('TasksPage (US2)', () => {
  afterEach(() => {
    setAccessToken(null);
    vi.restoreAllMocks();
  });

  it('shows empty state, validates required title, and creates a task', async () => {
    const user = userEvent.setup();
    setAccessToken('jwt-token');

    vi.spyOn(globalThis, 'fetch')
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({ items: [], page: 0, size: 50, totalElements: 0, totalPages: 0 }),
          {
            status: 200,
            headers: { 'Content-Type': 'application/json' },
          },
        ),
      )
      .mockResolvedValueOnce(
        new Response(JSON.stringify([]), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        }),
      )
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            id: 't-1',
            categoryId: null,
            categoryName: null,
            title: 'Write quarterly plan',
            details: 'Draft section 1',
            dueAt: '2026-12-10T10:00:00Z',
            dueTimeZone: 'UTC',
            priority: 'HIGH',
            status: 'TO_DO',
            overdue: true,
            completedAt: null,
            createdAt: '2026-12-15T00:00:00Z',
            updatedAt: '2026-12-15T00:00:00Z',
            version: 0,
          }),
          { status: 201, headers: { 'Content-Type': 'application/json' } },
        ),
      );

    render(<TasksPage userTimeZone="UTC" />);

    await waitFor(() => {
      expect(screen.getByText(/no tasks yet/i)).toBeInTheDocument();
    });

    await user.click(screen.getByRole('button', { name: /add task/i }));
    expect(screen.getByRole('alert')).toHaveTextContent(/title is required/i);

    await user.type(screen.getByLabelText(/task title/i), 'Write quarterly plan');
    await user.selectOptions(screen.getByLabelText(/^priority$/i), 'HIGH');
    await user.click(screen.getByRole('button', { name: /add task/i }));

    await waitFor(() => {
      expect(screen.getByText('Write quarterly plan')).toBeInTheDocument();
      expect(screen.getByText(/overdue/i)).toBeInTheDocument();
    });
  });

  it('shows failure state instead of silent empty results when request fails', async () => {
    setAccessToken('jwt-token');
    vi.spyOn(globalThis, 'fetch').mockRejectedValue(new Error('Network down'));

    render(<TasksPage userTimeZone="UTC" />);

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent(/unable to reach the server/i);
    });
  });
});
