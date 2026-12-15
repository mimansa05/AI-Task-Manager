import { useCallback, useEffect, useState, type FormEvent } from 'react';
import type { BoardData, CategoryItem, TaskItem, TaskStatus } from '../../shared/api/types';
import {
  createCategory,
  deleteCategory,
  fetchBoard,
  moveTaskStatus,
  renameCategory,
} from './boardApi';

const COLUMNS: Array<{ status: TaskStatus; label: string }> = [
  { status: 'TO_DO', label: 'To Do' },
  { status: 'IN_PROGRESS', label: 'In Progress' },
  { status: 'DONE', label: 'Done' },
];

export function BoardPage() {
  const [board, setBoard] = useState<BoardData>({
    columns: { TO_DO: [], IN_PROGRESS: [], DONE: [] },
    categories: [],
  });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [categoryName, setCategoryName] = useState('');
  const [renamingId, setRenamingId] = useState<string | null>(null);
  const [renameValue, setRenameValue] = useState('');

  const loadBoard = useCallback(async () => {
    setLoading(true);
    setError(null);
    const res = await fetchBoard();
    setLoading(false);
    if (!res.ok) {
      setError(res.error.detail);
      return;
    }
    setBoard(res.data);
  }, []);

  useEffect(() => {
    void loadBoard();
  }, [loadBoard]);

  async function handleCreateCategory(event: FormEvent) {
    event.preventDefault();
    setError(null);
    if (!categoryName.trim()) {
      setError('Category name is required.');
      return;
    }
    const res = await createCategory(categoryName.trim());
    if (!res.ok) {
      setError(res.error.detail);
      return;
    }
    setBoard((prev) => ({ ...prev, categories: [...prev.categories, res.data] }));
    setCategoryName('');
  }

  async function handleRenameCategory(event: FormEvent, category: CategoryItem) {
    event.preventDefault();
    setError(null);
    const res = await renameCategory(category.id, renameValue.trim());
    if (!res.ok) {
      setError(res.error.detail);
      return;
    }
    setRenamingId(null);
    await loadBoard();
  }

  async function handleDeleteCategory(category: CategoryItem) {
    setError(null);
    const res = await deleteCategory(category.id);
    if (!res.ok) {
      setError(res.error.detail);
      return;
    }
    await loadBoard();
  }

  async function handleMoveStatus(task: TaskItem, nextStatus: TaskStatus) {
    if (task.status === nextStatus) {
      return;
    }
    setError(null);
    const res = await moveTaskStatus(task.id, nextStatus, task.version);
    if (!res.ok) {
      setError(res.error.detail);
      if (res.error.status === 409) {
        await loadBoard();
      }
      return;
    }
    const updated = res.data;
    setBoard((prev) => {
      const strip = (items: TaskItem[]) => items.filter((t) => t.id !== updated.id);
      const columns = {
        TO_DO: strip(prev.columns.TO_DO),
        IN_PROGRESS: strip(prev.columns.IN_PROGRESS),
        DONE: strip(prev.columns.DONE),
      };
      columns[updated.status] = [updated, ...columns[updated.status]];
      return { ...prev, columns };
    });
  }

  return (
    <div className="stack">
      <section className="panel" aria-labelledby="categories-heading">
        <h1 id="categories-heading">Categories &amp; Kanban Board</h1>
        {error && (
          <div role="alert" className="banner banner-error">
            <span>{error}</span>
          </div>
        )}
        <form onSubmit={handleCreateCategory} className="row">
          <label className="field" style={{ flex: '1 1 240px' }}>
            <span>New category name</span>
            <input
              type="text"
              maxLength={60}
              value={categoryName}
              onChange={(e) => setCategoryName(e.target.value)}
            />
          </label>
          <button type="submit" className="btn btn-primary">
            Create category
          </button>
        </form>

        <div className="mt-md">
          {board.categories.length === 0 ? (
            <p className="muted">No categories yet. Create one to group your tasks.</p>
          ) : (
            <ul className="stack" style={{ listStyle: 'none', padding: 0 }}>
              {board.categories.map((cat) => (
                <li key={cat.id} className="row">
                  {renamingId === cat.id ? (
                    <form onSubmit={(e) => void handleRenameCategory(e, cat)} className="row">
                      <label className="field">
                        <span>Rename category</span>
                        <input
                          type="text"
                          maxLength={60}
                          value={renameValue}
                          onChange={(e) => setRenameValue(e.target.value)}
                        />
                      </label>
                      <button type="submit" className="btn btn-primary">
                        Save
                      </button>
                      <button
                        type="button"
                        className="btn btn-secondary"
                        onClick={() => setRenamingId(null)}
                      >
                        Cancel
                      </button>
                    </form>
                  ) : (
                    <>
                      <span className="badge">{cat.name}</span>
                      <button
                        type="button"
                        className="btn btn-secondary"
                        aria-label={`Rename category ${cat.name}`}
                        onClick={() => {
                          setRenamingId(cat.id);
                          setRenameValue(cat.name);
                        }}
                      >
                        Rename
                      </button>
                      <button
                        type="button"
                        className="btn btn-danger"
                        aria-label={`Delete category ${cat.name}`}
                        onClick={() => void handleDeleteCategory(cat)}
                      >
                        Delete
                      </button>
                    </>
                  )}
                </li>
              ))}
            </ul>
          )}
        </div>
      </section>

      {loading ? (
        <p role="status">Loading board...</p>
      ) : (
        <section aria-label="Kanban board" className="kanban-grid">
          {COLUMNS.map((col) => {
            const items = board.columns[col.status];
            return (
              <div key={col.status} className="kanban-column">
                <h2>{col.label}</h2>
                {items.length === 0 ? (
                  <p className="muted">No tasks in {col.label}.</p>
                ) : (
                  items.map((task) => (
                    <article key={task.id} className="task-card">
                      <strong>{task.title}</strong>
                      <div className="row mt-md">
                        <span className="badge">{task.priority}</span>
                        {task.categoryName && <span className="badge">{task.categoryName}</span>}
                        {task.overdue && <span className="badge badge-overdue">Overdue</span>}
                      </div>
                      <label className="field mt-md">
                        <span>Move status for {task.title}</span>
                        <select
                          aria-label={`Move status for ${task.title}`}
                          value={task.status}
                          onChange={(e) =>
                            void handleMoveStatus(task, e.target.value as TaskStatus)
                          }
                        >
                          <option value="TO_DO">To Do</option>
                          <option value="IN_PROGRESS">In Progress</option>
                          <option value="DONE">Done</option>
                        </select>
                      </label>
                    </article>
                  ))
                )}
              </div>
            );
          })}
        </section>
      )}
    </div>
  );
}
