import { useEffect, useState } from 'react';
import { BrowserRouter, NavLink, Navigate, Route, Routes } from 'react-router-dom';
import { AnalyticsPage } from '../features/analytics/AnalyticsPage';
import { AuthWorkspace } from '../features/auth/AuthWorkspace';
import { logoutAccount } from '../features/auth/authApi';
import { BoardPage } from '../features/board/BoardPage';
import { NotificationsPage } from '../features/notifications/NotificationsPage';
import { RecommendationsPage } from '../features/recommendations/RecommendationsPage';
import { TasksPage } from '../features/tasks/TasksPage';
import { refreshAccessSession, setUnauthorizedHandler } from '../shared/api/client';
import type { UserProfile } from '../shared/api/types';

export function App() {
  const [user, setUser] = useState<UserProfile | null>(null);
  const [bootstrapping, setBootstrapping] = useState(true);

  useEffect(() => {
    setUnauthorizedHandler(() => setUser(null));
    let active = true;
    refreshAccessSession().then((session) => {
      if (active) {
        setUser(session?.user ?? null);
        setBootstrapping(false);
      }
    });
    return () => {
      active = false;
      setUnauthorizedHandler(null);
    };
  }, []);

  async function handleSignOut() {
    await logoutAccount();
    setUser(null);
  }

  if (bootstrapping) {
    return (
      <main className="auth-shell">
        <p role="status">Loading workspace...</p>
      </main>
    );
  }

  return (
    <BrowserRouter>
      {!user ? (
        <AuthWorkspace onAuthenticated={setUser} />
      ) : (
        <div className="app-shell">
          <header className="topbar">
            <div className="row">
              <strong>AI Task Manager</strong>
              <span className="muted">{user.email}</span>
            </div>
            <nav aria-label="Workspace sections" className="topbar-nav">
              <NavLink to="/tasks">Tasks</NavLink>
              <NavLink to="/board">Board</NavLink>
              <NavLink to="/notifications">Notifications</NavLink>
              <NavLink to="/recommendations">AI Insights</NavLink>
              <NavLink to="/analytics">Analytics</NavLink>
            </nav>
            <button type="button" className="btn btn-secondary" onClick={handleSignOut}>
              Sign out
            </button>
          </header>
          <main className="workspace-main">
            <Routes>
              <Route path="/tasks" element={<TasksPage userTimeZone={user.timeZone} />} />
              <Route path="/board" element={<BoardPage />} />
              <Route path="/notifications" element={<NotificationsPage />} />
              <Route path="/recommendations" element={<RecommendationsPage />} />
              <Route path="/analytics" element={<AnalyticsPage userTimeZone={user.timeZone} />} />
              <Route path="*" element={<Navigate to="/tasks" replace />} />
            </Routes>
          </main>
        </div>
      )}
    </BrowserRouter>
  );
}
