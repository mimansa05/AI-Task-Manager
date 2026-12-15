import { useState, type FormEvent } from 'react';
import { Link, Route, Routes, useSearchParams } from 'react-router-dom';
import type { UserProfile } from '../../shared/api/types';
import {
  confirmPasswordReset,
  loginAccount,
  registerAccount,
  requestPasswordReset,
  resendVerificationEmail,
  verifyEmailToken,
} from './authApi';

interface AuthWorkspaceProps {
  onAuthenticated: (user: UserProfile) => void;
}

export function AuthWorkspace({ onAuthenticated }: AuthWorkspaceProps) {
  return (
    <div className="auth-shell">
      <div className="auth-card">
        <header className="auth-header">
          <p className="eyebrow">AI Task Manager</p>
        </header>
        <Routes>
          <Route path="/register" element={<RegisterView />} />
          <Route path="/verify-email" element={<VerifyEmailView />} />
          <Route path="/forgot-password" element={<ForgotPasswordView />} />
          <Route path="/reset-password" element={<ResetPasswordView />} />
          <Route path="*" element={<LoginView onAuthenticated={onAuthenticated} />} />
        </Routes>
      </div>
    </div>
  );
}

function LoginView({ onAuthenticated }: { onAuthenticated: (user: UserProfile) => void }) {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setError(null);
    if (!email.trim() || !password) {
      setError('Enter your email address and password.');
      return;
    }
    setBusy(true);
    const result = await loginAccount(email.trim(), password);
    setBusy(false);
    if (!result.ok) {
      setError(result.error.detail);
      return;
    }
    onAuthenticated(result.data.user);
  }

  return (
    <section aria-labelledby="login-heading">
      <h1 id="login-heading">Sign in</h1>
      <p className="muted">Access your private tasks, board, reminders, and analytics.</p>
      {error && (
        <div role="alert" className="banner banner-error">
          {error}
        </div>
      )}
      <form onSubmit={handleSubmit} noValidate className="stack">
        <label className="field">
          <span>Email address</span>
          <input
            type="email"
            autoComplete="email"
            required
            value={email}
            onChange={(e) => setEmail(e.target.value)}
          />
        </label>
        <label className="field">
          <span>Password</span>
          <input
            type="password"
            autoComplete="current-password"
            required
            value={password}
            onChange={(e) => setPassword(e.target.value)}
          />
        </label>
        <button type="submit" disabled={busy} className="btn btn-primary">
          {busy ? 'Signing in...' : 'Sign in'}
        </button>
      </form>
      <nav aria-label="Account actions" className="auth-links">
        <Link to="/register">Create account</Link>
        <Link to="/forgot-password">Reset password</Link>
        <Link to="/verify-email">Verify email</Link>
      </nav>
    </section>
  );
}

function RegisterView() {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [statusMessage, setStatusMessage] = useState<string | null>(null);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setError(null);
    setStatusMessage(null);
    if (!email.trim() || !email.includes('@')) {
      setError('Enter a valid email address.');
      return;
    }
    if (password.length < 12) {
      setError('Password must be at least 12 characters.');
      return;
    }
    const timeZone = Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC';
    setBusy(true);
    const result = await registerAccount(email.trim(), password, timeZone);
    setBusy(false);
    if (!result.ok) {
      setError(result.error.detail);
      return;
    }
    setStatusMessage(result.data.message);
  }

  return (
    <section aria-labelledby="register-heading">
      <h1 id="register-heading">Create account</h1>
      <p className="muted">Verify your email address before opening your task workspace.</p>
      {error && (
        <div role="alert" className="banner banner-error">
          {error}
        </div>
      )}
      {statusMessage && (
        <div role="status" className="banner banner-success">
          {statusMessage}
        </div>
      )}
      <form onSubmit={handleSubmit} noValidate className="stack">
        <label className="field">
          <span>Email address</span>
          <input
            type="email"
            autoComplete="email"
            required
            value={email}
            onChange={(e) => setEmail(e.target.value)}
          />
        </label>
        <label className="field">
          <span>Password</span>
          <input
            type="password"
            autoComplete="new-password"
            required
            minLength={12}
            value={password}
            onChange={(e) => setPassword(e.target.value)}
          />
        </label>
        <button type="submit" disabled={busy} className="btn btn-primary">
          {busy ? 'Creating account...' : 'Create account'}
        </button>
      </form>
      <nav aria-label="Account actions" className="auth-links">
        <Link to="/login">Sign in</Link>
        <Link to="/verify-email">Verify email</Link>
      </nav>
    </section>
  );
}

function VerifyEmailView() {
  const [searchParams] = useSearchParams();
  const [token, setToken] = useState(searchParams.get('token') ?? '');
  const [resendEmail, setResendEmail] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [statusMessage, setStatusMessage] = useState<string | null>(null);

  async function handleVerify(event: FormEvent) {
    event.preventDefault();
    setError(null);
    setStatusMessage(null);
    if (!token.trim()) {
      setError('Enter the verification token from your email.');
      return;
    }
    setBusy(true);
    const result = await verifyEmailToken(token.trim());
    setBusy(false);
    if (!result.ok) {
      setError(result.error.detail);
      return;
    }
    setStatusMessage(result.data.message);
  }

  async function handleResend(event: FormEvent) {
    event.preventDefault();
    setError(null);
    setStatusMessage(null);
    if (!resendEmail.trim()) {
      setError('Enter your email address to resend verification.');
      return;
    }
    setBusy(true);
    const result = await resendVerificationEmail(resendEmail.trim());
    setBusy(false);
    if (!result.ok) {
      setError(result.error.detail);
      return;
    }
    setStatusMessage(result.data.message);
  }

  return (
    <section aria-labelledby="verify-heading">
      <h1 id="verify-heading">Verify email</h1>
      {error && (
        <div role="alert" className="banner banner-error">
          {error}
        </div>
      )}
      {statusMessage && (
        <div role="status" className="banner banner-success">
          {statusMessage}
        </div>
      )}
      <form onSubmit={handleVerify} className="stack">
        <label className="field">
          <span>Verification token</span>
          <input type="text" value={token} onChange={(e) => setToken(e.target.value)} required />
        </label>
        <button type="submit" disabled={busy} className="btn btn-primary">
          Verify email
        </button>
      </form>
      <form onSubmit={handleResend} className="stack mt-md">
        <label className="field">
          <span>Resend verification to email</span>
          <input
            type="email"
            value={resendEmail}
            onChange={(e) => setResendEmail(e.target.value)}
          />
        </label>
        <button type="submit" disabled={busy} className="btn btn-secondary">
          Resend verification link
        </button>
      </form>
      <nav aria-label="Account actions" className="auth-links">
        <Link to="/login">Sign in</Link>
        <Link to="/forgot-password">Reset password</Link>
      </nav>
    </section>
  );
}

function ForgotPasswordView() {
  const [email, setEmail] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [statusMessage, setStatusMessage] = useState<string | null>(null);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setError(null);
    setStatusMessage(null);
    if (!email.trim()) {
      setError('Enter your email address.');
      return;
    }
    setBusy(true);
    const result = await requestPasswordReset(email.trim());
    setBusy(false);
    if (!result.ok) {
      setError(result.error.detail);
      return;
    }
    setStatusMessage(result.data.message);
  }

  return (
    <section aria-labelledby="forgot-heading">
      <h1 id="forgot-heading">Reset password</h1>
      {error && (
        <div role="alert" className="banner banner-error">
          {error}
        </div>
      )}
      {statusMessage && (
        <div role="status" className="banner banner-success">
          {statusMessage}
        </div>
      )}
      <form onSubmit={handleSubmit} className="stack">
        <label className="field">
          <span>Email address</span>
          <input
            type="email"
            autoComplete="email"
            required
            value={email}
            onChange={(e) => setEmail(e.target.value)}
          />
        </label>
        <button type="submit" disabled={busy} className="btn btn-primary">
          Send reset link
        </button>
      </form>
      <nav aria-label="Account actions" className="auth-links">
        <Link to="/login">Sign in</Link>
        <Link to="/reset-password">Have a reset token?</Link>
      </nav>
    </section>
  );
}

function ResetPasswordView() {
  const [searchParams] = useSearchParams();
  const [token, setToken] = useState(searchParams.get('token') ?? '');
  const [newPassword, setNewPassword] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [statusMessage, setStatusMessage] = useState<string | null>(null);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setError(null);
    setStatusMessage(null);
    if (!token.trim()) {
      setError('Reset token is required.');
      return;
    }
    if (newPassword.length < 12) {
      setError('New password must be at least 12 characters.');
      return;
    }
    setBusy(true);
    const result = await confirmPasswordReset(token.trim(), newPassword);
    setBusy(false);
    if (!result.ok) {
      setError(result.error.detail);
      return;
    }
    setStatusMessage(result.data.message);
  }

  return (
    <section aria-labelledby="reset-confirm-heading">
      <h1 id="reset-confirm-heading">Choose a new password</h1>
      {error && (
        <div role="alert" className="banner banner-error">
          {error}
        </div>
      )}
      {statusMessage && (
        <div role="status" className="banner banner-success">
          {statusMessage}
        </div>
      )}
      <form onSubmit={handleSubmit} className="stack">
        <label className="field">
          <span>Reset token</span>
          <input type="text" required value={token} onChange={(e) => setToken(e.target.value)} />
        </label>
        <label className="field">
          <span>New password</span>
          <input
            type="password"
            autoComplete="new-password"
            minLength={12}
            required
            value={newPassword}
            onChange={(e) => setNewPassword(e.target.value)}
          />
        </label>
        <button type="submit" disabled={busy} className="btn btn-primary">
          Update password
        </button>
      </form>
      <nav aria-label="Account actions" className="auth-links">
        <Link to="/login">Sign in</Link>
      </nav>
    </section>
  );
}
