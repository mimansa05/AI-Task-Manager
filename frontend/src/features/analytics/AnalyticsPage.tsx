import { useCallback, useEffect, useState, type FormEvent } from 'react';
import type { AnalyticsSummary } from '../../shared/api/types';
import { fetchAnalyticsSummary } from './analyticsApi';

interface AnalyticsPageProps {
  userTimeZone: string;
}

export function AnalyticsPage({ userTimeZone }: AnalyticsPageProps) {
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [summary, setSummary] = useState<AnalyticsSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadSummary = useCallback(
    async (rangeFrom?: string, rangeTo?: string) => {
      setLoading(true);
      setError(null);
      const res = await fetchAnalyticsSummary({
        from: rangeFrom || undefined,
        to: rangeTo || undefined,
        timeZone: userTimeZone,
      });
      setLoading(false);
      if (!res.ok) {
        setError(res.error.detail);
        return;
      }
      setSummary(res.data);
      setFrom(res.data.from);
      setTo(res.data.to);
    },
    [userTimeZone],
  );

  useEffect(() => {
    void loadSummary();
  }, [loadSummary]);

  async function handleApply(event: FormEvent) {
    event.preventDefault();
    await loadSummary(from, to);
  }

  const isEmptyActivity =
    summary !== null &&
    summary.tasksCreated === 0 &&
    summary.tasksCompleted === 0 &&
    summary.tasksDueInRange === 0 &&
    summary.overdueTasks === 0;

  return (
    <section className="panel" aria-labelledby="analytics-heading">
      <h1 id="analytics-heading">Productivity Analytics</h1>
      <p className="muted">Defaults to the previous 30 days in {userTimeZone}.</p>

      <form onSubmit={handleApply} className="row mt-md">
        <label className="field">
          <span>From date</span>
          <input type="date" value={from} onChange={(e) => setFrom(e.target.value)} />
        </label>
        <label className="field">
          <span>To date</span>
          <input type="date" value={to} onChange={(e) => setTo(e.target.value)} />
        </label>
        <button type="submit" className="btn btn-primary">
          Apply range
        </button>
      </form>

      {loading && <p role="status">Loading analytics...</p>}
      {!loading && error && (
        <div role="alert" className="banner banner-error mt-md">
          <p>{error}</p>
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => void loadSummary(from, to)}
          >
            Retry
          </button>
        </div>
      )}

      {!loading && !error && summary && (
        <div className="stack mt-md">
          {isEmptyActivity && <p className="muted">No task activity in the selected range.</p>}
          <div className="metrics-grid">
            <div className="metric-tile" aria-label="Tasks created">
              <p className="muted">Tasks created</p>
              <strong>{summary.tasksCreated}</strong>
            </div>
            <div className="metric-tile" aria-label="Tasks completed">
              <p className="muted">Tasks completed</p>
              <strong>{summary.tasksCompleted}</strong>
            </div>
            <div className="metric-tile" aria-label="Completion rate">
              <p className="muted">Completion rate</p>
              <strong>
                {summary.completionRateAvailable && summary.completionRate !== null
                  ? `${summary.completionRate}%`
                  : 'Unavailable (no tasks due)'}
              </strong>
            </div>
            <div className="metric-tile" aria-label="Overdue tasks">
              <p className="muted">Overdue tasks</p>
              <strong>{summary.overdueTasks}</strong>
            </div>
          </div>
        </div>
      )}
    </section>
  );
}
