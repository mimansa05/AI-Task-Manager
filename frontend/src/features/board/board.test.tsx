import { afterEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { BoardPage } from './BoardPage';
import { setAccessToken } from '../../shared/api/client';

describe('BoardPage (US3)', () => {
  afterEach(() => {
    setAccessToken(null);
    vi.restoreAllMocks();
  });

  it('renders the three fixed Kanban columns, category controls, and keyboard status move', async () => {
    const user = userEvent.setup();
    setAccessToken('jwt-token');

    vi.spyOn(globalThis, 'fetch')
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            columns: {
              TO_DO: [
                {
                  id: 't-1',
                  categoryId: 'c-1',
                  categoryName: 'Work',
                  title: 'Design board layout',
                  details: null,
                  dueAt: null,
                  dueTimeZone: null,
                  priority: 'HIGH',
                  status: 'TO_DO',
                  overdue: false,
                  completedAt: null,
                  createdAt: '2026-12-15T00:00:00Z',
                  updatedAt: '2026-12-15T00:00:00Z',
                  version: 0,
                },
              ],
              IN_PROGRESS: [],
              DONE: [],
            },
            categories: [
              {
                id: 'c-1',
                name: 'Work',
                createdAt: '2026-12-15T00:00:00Z',
                updatedAt: '2026-12-15T00:00:00Z',
              },
            ],
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } },
        ),
      )
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            id: 't-1',
            categoryId: 'c-1',
            categoryName: 'Work',
            title: 'Design board layout',
            details: null,
            dueAt: null,
            dueTimeZone: null,
            priority: 'HIGH',
            status: 'IN_PROGRESS',
            overdue: false,
            completedAt: null,
            createdAt: '2026-12-15T00:00:00Z',
            updatedAt: '2026-12-15T00:01:00Z',
            version: 1,
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } },
        ),
      );

    render(<BoardPage />);

    await waitFor(() => {
      expect(screen.getByRole('heading', { name: /^to do$/i })).toBeInTheDocument();
      expect(screen.getByRole('heading', { name: /^in progress$/i })).toBeInTheDocument();
      expect(screen.getByRole('heading', { name: /^done$/i })).toBeInTheDocument();
    });

    expect(screen.getByText('Design board layout')).toBeInTheDocument();
    const moveSelect = screen.getByLabelText(/move status for design board layout/i);
    await user.selectOptions(moveSelect, 'IN_PROGRESS');

    await waitFor(() => {
      expect(screen.getByLabelText(/move status for design board layout/i)).toHaveValue(
        'IN_PROGRESS',
      );
    });
  });

  it('shows category empty state when no categories exist', async () => {
    setAccessToken('jwt-token');
    vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce(
      new Response(
        JSON.stringify({
          columns: { TO_DO: [], IN_PROGRESS: [], DONE: [] },
          categories: [],
        }),
        { status: 200, headers: { 'Content-Type': 'application/json' } },
      ),
    );

    render(<BoardPage />);

    await waitFor(() => {
      expect(screen.getByText(/no categories yet/i)).toBeInTheDocument();
    });
  });
});
