import { useCallback, useEffect, useState, type FormEvent } from 'react';
import type { CategoryItem, TaskItem, TaskPriority, TaskStatus } from '../../shared/api/types';
import { createTask, deleteTask, listTaskCategories, listTasks, updateTask } from './tasksApi';

interface TasksPageProps {
  userTimeZone: string;
}

export function TasksPage({ userTimeZone }: TasksPageProps) {
  const [tasks, setTasks] = useState<TaskItem[]>([]);
  const [categories, setCategories] = useState<CategoryItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const [title, setTitle] = useState('');
  const [details, setDetails] = useState('');
  const [dueLocal, setDueLocal] = useState('');
  const [priority, setPriority] = useState<TaskPriority>('MEDIUM');
  const [categoryId, setCategoryId] = useState('');
  const [saving, setSaving] = useState(false);

  const [filterStatus, setFilterStatus] = useState<string>('');
  const [filterPriority, setFilterPriority] = useState<string>('');
  const [editingId, setEditingId] = useState<string | null>(null);
  const [editTitle, setEditTitle] = useState('');
  const [editDetails, setEditDetails] = useState('');
  const [editPriority, setEditPriority] = useState<TaskPriority>('MEDIUM');
  const [editStatus, setEditStatus] = useState<TaskStatus>('TO_DO');
  const [editVersion, setEditVersion] = useState(0);

  const loadData = useCallback(async () => {
    setLoading(true);
    setLoadError(null);
    const [taskRes, catRes] = await Promise.all([
      listTasks({
        status: filterStatus ? (filterStatus as TaskStatus) : undefined,
        priority: filterPriority ? (filterPriority as TaskPriority) : undefined,
      }),
      listTaskCategories(),
    ]);
    setLoading(false);
    if (!taskRes.ok) {
      setLoadError(taskRes.error.detail);
      return;
    }
    setTasks(taskRes.data.items);
    if (catRes.ok) {
      setCategories(catRes.data);
    }
  }, [filterStatus, filterPriority]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  async function handleCreate(event: FormEvent) {
    event.preventDefault();
    setActionError(null);
    if (!title.trim()) {
      setActionError('Task title is required.');
      return;
    }
    setSaving(true);
    const dueIso = dueLocal ? new Date(dueLocal).toISOString() : null;
    const res = await createTask({
      title: title.trim(),
      details: details.trim() || null,
      dueAt: dueIso,
      dueTimeZone: dueIso ? userTimeZone : null,
      priority,
      status: 'TO_DO',
      categoryId: categoryId || null,
    });
    setSaving(false);
    if (!res.ok) {
      setActionError(res.error.detail);
      return;
    }
    setTasks((prev) => [res.data, ...prev]);
    setTitle('');
    setDetails('');
    setDueLocal('');
    setPriority('MEDIUM');
    setCategoryId('');
  }

  function startEdit(task: TaskItem) {
    setActionError(null);
    setEditingId(task.id);
    setEditTitle(task.title);
    setEditDetails(task.details ?? '');
    setEditPriority(task.priority);
    setEditStatus(task.status);
    setEditVersion(task.version);
  }

  async function handleSaveEdit(event: FormEvent, taskId: string) {
    event.preventDefault();
    setActionError(null);
    if (!editTitle.trim()) {
      setActionError('Task title is required.');
      return;
    }
    const res = await updateTask(taskId, {
      version: editVersion,
      title: editTitle.trim(),
      details: editDetails.trim() || null,
      clearDetails: !editDetails.trim(),
      priority: editPriority,
      status: editStatus,
    });
    if (!res.ok) {
      setActionError(res.error.detail);
      if (res.error.status === 409) {
        await loadData();
      }
      return;
    }
    setTasks((prev) => prev.map((item) => (item.id === taskId ? res.data : item)));
    setEditingId(null);
  }

  async function handleDelete(taskId: string) {
    setActionError(null);
    const res = await deleteTask(taskId);
    if (!res.ok) {
      setActionError(res.error.detail);
      return;
    }
    setTasks((prev) => prev.filter((item) => item.id !== taskId));
  }

  return (
    <div className="stack">
      <section className="panel" aria-labelledby="create-task-heading">
        <h1 id="create-task-heading">Personal Tasks</h1>
        {actionError && (
          <div role="alert" className="banner banner-error">
            {actionError}
          </div>
        )}
        <form onSubmit={handleCreate} noValidate className="stack">
          <div className="row">
            <label className="field" style={{ flex: '2 1 260px' }}>
              <span>Task title</span>
              <input
                type="text"
                maxLength={200}
                value={title}
                onChange={(e) => setTitle(e.target.value)}
              />
            </label>
            <label className="field" style={{ flex: '1 1 140px' }}>
              <span>Priority</span>
              <select
                value={priority}
                onChange={(e) => setPriority(e.target.value as TaskPriority)}
              >
                <option value="LOW">Low</option>
                <option value="MEDIUM">Medium</option>
                <option value="HIGH">High</option>
              </select>
            </label>
            <label className="field" style={{ flex: '1 1 180px' }}>
              <span>Deadline</span>
              <input
                type="datetime-local"
                value={dueLocal}
                onChange={(e) => setDueLocal(e.target.value)}
              />
            </label>
            <label className="field" style={{ flex: '1 1 160px' }}>
              <span>Category</span>
              <select value={categoryId} onChange={(e) => setCategoryId(e.target.value)}>
                <option value="">Uncategorized</option>
                {categories.map((cat) => (
                  <option key={cat.id} value={cat.id}>
                    {cat.name}
                  </option>
                ))}
              </select>
            </label>
          </div>
          <label className="field">
            <span>Details</span>
            <textarea
              rows={2}
              maxLength={5000}
              value={details}
              onChange={(e) => setDetails(e.target.value)}
            />
          </label>
          <div>
            <button type="submit" disabled={saving} className="btn btn-primary">
              {saving ? 'Adding...' : 'Add task'}
            </button>
          </div>
        </form>
      </section>

      <section className="panel" aria-labelledby="task-list-heading">
        <div className="row" style={{ justifyContent: 'space-between' }}>
          <h2 id="task-list-heading">Your task list</h2>
          <div className="row">
            <label className="field">
              <span>Filter status</span>
              <select value={filterStatus} onChange={(e) => setFilterStatus(e.target.value)}>
                <option value="">All statuses</option>
                <option value="TO_DO">To Do</option>
                <option value="IN_PROGRESS">In Progress</option>
                <option value="DONE">Done</option>
              </select>
            </label>
            <label className="field">
              <span>Filter priority</span>
              <select value={filterPriority} onChange={(e) => setFilterPriority(e.target.value)}>
                <option value="">All priorities</option>
                <option value="LOW">Low</option>
                <option value="MEDIUM">Medium</option>
                <option value="HIGH">High</option>
              </select>
            </label>
          </div>
        </div>

        {loading && <p role="status">Loading tasks...</p>}
        {!loading && loadError && (
          <div role="alert" className="banner banner-error">
            <p>{loadError}</p>
            <button type="button" className="btn btn-secondary" onClick={() => void loadData()}>
              Retry
            </button>
          </div>
        )}
        {!loading && !loadError && tasks.length === 0 && (
          <p className="muted">No tasks yet. Add your first task above.</p>
        )}
        {!loading &&
          !loadError &&
          tasks.map((task) => (
            <article key={task.id} className="task-card">
              {editingId === task.id ? (
                <form onSubmit={(e) => void handleSaveEdit(e, task.id)} className="stack">
                  <label className="field">
                    <span>Edit title</span>
                    <input
                      type="text"
                      value={editTitle}
                      onChange={(e) => setEditTitle(e.target.value)}
                    />
                  </label>
                  <label className="field">
                    <span>Edit details</span>
                    <textarea
                      rows={2}
                      value={editDetails}
                      onChange={(e) => setEditDetails(e.target.value)}
                    />
                  </label>
                  <div className="row">
                    <label className="field">
                      <span>Edit priority</span>
                      <select
                        value={editPriority}
                        onChange={(e) => setEditPriority(e.target.value as TaskPriority)}
                      >
                        <option value="LOW">Low</option>
                        <option value="MEDIUM">Medium</option>
                        <option value="HIGH">High</option>
                      </select>
                    </label>
                    <label className="field">
                      <span>Edit status</span>
                      <select
                        value={editStatus}
                        onChange={(e) => setEditStatus(e.target.value as TaskStatus)}
                      >
                        <option value="TO_DO">To Do</option>
                        <option value="IN_PROGRESS">In Progress</option>
                        <option value="DONE">Done</option>
                      </select>
                    </label>
                  </div>
                  <div className="row">
                    <button type="submit" className="btn btn-primary">
                      Save changes
                    </button>
                    <button
                      type="button"
                      className="btn btn-secondary"
                      onClick={() => setEditingId(null)}
                    >
                      Cancel
                    </button>
                  </div>
                </form>
              ) : (
                <div>
                  <div className="row" style={{ justifyContent: 'space-between' }}>
                    <strong>{task.title}</strong>
                    <div className="row">
                      <span className="badge">{task.priority}</span>
                      <span className="badge">{task.status}</span>
                      {task.categoryName && <span className="badge">{task.categoryName}</span>}
                      {task.overdue && <span className="badge badge-overdue">Overdue</span>}
                    </div>
                  </div>
                  {task.details && <p className="muted">{task.details}</p>}
                  {task.dueAt && (
                    <p className="muted">
                      Due: {new Date(task.dueAt).toLocaleString()} ({task.dueTimeZone ?? 'UTC'})
                    </p>
                  )}
                  <div className="row">
                    <button
                      type="button"
                      className="btn btn-secondary"
                      onClick={() => startEdit(task)}
                    >
                      Edit
                    </button>
                    <button
                      type="button"
                      className="btn btn-danger"
                      onClick={() => void handleDelete(task.id)}
                    >
                      Delete
                    </button>
                  </div>
                </div>
              )}
            </article>
          ))}
      </section>
    </div>
  );
}
