import { useCallback, useEffect, useState } from 'react';
import type { AiConsentState, RecommendationRun } from '../../shared/api/types';
import {
  dismissRecommendationItem,
  generateRecommendations,
  getAiConsent,
  getRecommendations,
  grantAiConsent,
  revokeAiConsent,
  selectRecommendationItem,
} from './recommendationsApi';

export function RecommendationsPage() {
  const [consent, setConsent] = useState<AiConsentState | null>(null);
  const [run, setRun] = useState<RecommendationRun | null>(null);
  const [loading, setLoading] = useState(true);
  const [generating, setGenerating] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [statusMessage, setStatusMessage] = useState<string | null>(null);

  const loadState = useCallback(async () => {
    setLoading(true);
    setError(null);
    const consentRes = await getAiConsent();
    if (!consentRes.ok) {
      setLoading(false);
      setError(consentRes.error.detail);
      return;
    }
    setConsent(consentRes.data);
    if (consentRes.data.consented) {
      const recRes = await getRecommendations();
      if (recRes.ok) {
        setRun(recRes.data);
      } else {
        setError(recRes.error.detail);
      }
    } else {
      setRun(null);
    }
    setLoading(false);
  }, []);

  useEffect(() => {
    void loadState();
  }, [loadState]);

  async function handleGrantConsent() {
    if (!consent) return;
    setError(null);
    setStatusMessage(null);
    const res = await grantAiConsent(consent.disclosureVersion);
    if (!res.ok) {
      setError(res.error.detail);
      return;
    }
    setConsent(res.data);
    const recRes = await getRecommendations();
    if (recRes.ok) {
      setRun(recRes.data);
    }
  }

  async function handleRevokeConsent() {
    setError(null);
    setStatusMessage(null);
    const res = await revokeAiConsent();
    if (!res.ok) {
      setError(res.error.detail);
      return;
    }
    setRun(null);
    setConsent((prev) =>
      prev ? { ...prev, consented: false, revokedAt: new Date().toISOString() } : prev,
    );
  }

  async function handleGenerate() {
    setError(null);
    setStatusMessage(null);
    setGenerating(true);
    const res = await generateRecommendations();
    setGenerating(false);
    if (!res.ok) {
      setError(res.error.detail);
      return;
    }
    setRun(res.data);
  }

  async function handleDismiss(itemId: string) {
    setError(null);
    const res = await dismissRecommendationItem(itemId);
    if (!res.ok) {
      setError(res.error.detail);
      return;
    }
    setRun((prev) =>
      prev ? { ...prev, items: prev.items.filter((item) => item.id !== itemId) } : prev,
    );
  }

  async function handleSelect(itemId: string, title: string) {
    setError(null);
    const res = await selectRecommendationItem(itemId);
    if (!res.ok) {
      setError(res.error.detail);
      return;
    }
    setRun((prev) =>
      prev
        ? {
            ...prev,
            items: prev.items.map((item) => (item.id === itemId ? { ...item, ...res.data } : item)),
          }
        : prev,
    );
    setStatusMessage(`Marked "${title}" as your selected focus. No task fields were changed.`);
  }

  return (
    <div className="stack">
      <section className="panel" aria-labelledby="ai-heading">
        <h1 id="ai-heading">AI Task Recommendations</h1>
        {loading && <p role="status">Loading recommendation settings...</p>}
        {error && (
          <div role="alert" className="banner banner-error">
            <span>{error}</span>
          </div>
        )}
        {statusMessage && (
          <div role="status" className="banner banner-success">
            <span>{statusMessage}</span>
          </div>
        )}

        {!loading && consent && !consent.consented && (
          <div className="banner banner-warning">
            <h2>Recommendations require explicit consent</h2>
            <p>{consent.disclosureSummary}</p>
            <p>
              <strong>Disclosed fields ({consent.disclosureVersion}):</strong>{' '}
              {consent.disclosedFields.join(', ')}
            </p>
            <button
              type="button"
              className="btn btn-primary"
              onClick={() => void handleGrantConsent()}
            >
              Accept &amp; enable AI recommendations
            </button>
          </div>
        )}

        {!loading && consent?.consented && (
          <div className="stack">
            <div className="row" style={{ justifyContent: 'space-between' }}>
              <p className="muted">
                Consent active ({consent.disclosureVersion}). Suggestions are advisory and never
                change tasks automatically.
              </p>
              <div className="row">
                <button
                  type="button"
                  disabled={generating}
                  className="btn btn-primary"
                  onClick={() => void handleGenerate()}
                >
                  {generating ? 'Generating...' : 'Generate recommendations'}
                </button>
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={() => void handleRevokeConsent()}
                >
                  Revoke consent
                </button>
              </div>
            </div>

            {run?.resultState === 'EMPTY_ELIGIBLE_TASKS' && (
              <p className="muted">No recommendations available: you have no incomplete tasks.</p>
            )}

            {run?.resultState === 'NOT_GENERATED' && (
              <p className="muted">
                {run.message ?? 'Click "Generate recommendations" to prioritize incomplete tasks.'}
              </p>
            )}

            {run?.resultState === 'READY' && run.items.length === 0 && (
              <p className="muted">All recommendations in this run were dismissed.</p>
            )}

            {run?.resultState === 'READY' && run.items.length > 0 && (
              <ol className="stack" style={{ paddingLeft: '1.25rem' }}>
                {run.items.map((item) => (
                  <li key={item.id} className="task-card">
                    <div className="row" style={{ justifyContent: 'space-between' }}>
                      <strong>{item.taskTitle}</strong>
                      <div className="row">
                        <span className="badge">Rank #{item.rank}</span>
                        {item.taskPriority && <span className="badge">{item.taskPriority}</span>}
                        {item.selectedAt && <span className="badge">Selected</span>}
                      </div>
                    </div>
                    <p className="muted">{item.reason}</p>
                    <div className="row">
                      <button
                        type="button"
                        className="btn btn-primary"
                        onClick={() => void handleSelect(item.id, item.taskTitle)}
                      >
                        Choose to act
                      </button>
                      <button
                        type="button"
                        className="btn btn-secondary"
                        onClick={() => void handleDismiss(item.id)}
                      >
                        Dismiss
                      </button>
                    </div>
                  </li>
                ))}
              </ol>
            )}
          </div>
        )}
      </section>
    </div>
  );
}
