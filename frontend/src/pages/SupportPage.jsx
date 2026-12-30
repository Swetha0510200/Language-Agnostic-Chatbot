import { useCallback, useEffect, useState } from 'react';
import { CheckCircle2, LifeBuoy, PlusCircle } from 'lucide-react';
import api from '../api/client';
import AppShell from '../components/AppShell';
import { useAuth } from '../context/AuthContext';

export default function SupportPage() {
  const { user } = useAuth();
  const [tickets, setTickets] = useState([]);
  const [subject, setSubject] = useState('');
  const [description, setDescription] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [msg, setMsg] = useState('');

  const loadTickets = useCallback(async () => {
    try {
      const { data } = await api.get('/support');
      setTickets(data);
    } catch {}
  }, []);

  useEffect(() => {
    loadTickets();
  }, [loadTickets]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!subject.trim() || !description.trim()) return;
    setSubmitting(true);
    setMsg('');
    try {
      await api.post('/support', {
        subject: subject.trim(),
        description: description.trim(),
        preferredLanguage: user?.preferredLanguageCode || 'en',
      });
      setSubject('');
      setDescription('');
      setMsg('Support request submitted. An administrator will review it shortly.');
      await loadTickets();
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AppShell>
      <div className="scroll-region flex-1 p-4 sm:p-8">
        <div className="mx-auto max-w-4xl space-y-6">
          <div>
            <h1 className="text-2xl font-bold tracking-tight">Human Support Escalation</h1>
            <p className="text-sm text-[var(--text-secondary)]">
              Create a support request when verified knowledge documents do not cover your query.
            </p>
          </div>

          {msg && (
            <div className="flex items-center gap-2 rounded-xl border border-emerald-200 dark:border-emerald-900 bg-emerald-50 dark:bg-emerald-950/50 p-3 text-sm text-emerald-700 dark:text-emerald-300">
              <CheckCircle2 className="h-4 w-4" />
              <span>{msg}</span>
            </div>
          )}

          <form
            onSubmit={handleSubmit}
            className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 space-y-4 shadow-xs"
          >
            <h2 className="text-base font-semibold flex items-center gap-2">
              <PlusCircle className="h-4.5 w-4.5 text-blue-600" /> New Support Request
            </h2>
            <div>
              <label htmlFor="ticket-subject" className="block text-xs font-medium mb-1">
                Subject *
              </label>
              <input
                id="ticket-subject"
                type="text"
                required
                value={subject}
                onChange={(e) => setSubject(e.target.value)}
                placeholder="Brief summary of your question or issue"
                className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3.5 py-2 text-sm"
              />
            </div>
            <div>
              <label htmlFor="ticket-desc" className="block text-xs font-medium mb-1">
                Detailed Description *
              </label>
              <textarea
                id="ticket-desc"
                rows={3}
                required
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                placeholder="Provide context, language, or missing document details..."
                className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] p-3 text-sm"
              />
            </div>
            <button
              type="submit"
              disabled={submitting}
              className="rounded-xl bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-60"
            >
              {submitting ? 'Submitting...' : 'Submit Ticket'}
            </button>
          </form>

          <div className="space-y-3">
            <h2 className="text-base font-semibold">My Support Tickets</h2>
            {tickets.length === 0 ? (
              <div className="rounded-2xl border border-dashed border-[var(--border-subtle)] bg-[var(--bg-surface)] p-8 text-center text-sm text-[var(--text-secondary)]">
                You have not submitted any support requests yet.
              </div>
            ) : (
              tickets.map((t) => (
                <div
                  key={t.id}
                  className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-4 space-y-2"
                >
                  <div className="flex items-center justify-between gap-2">
                    <div className="flex items-center gap-2 font-semibold text-sm">
                      <LifeBuoy className="h-4 w-4 text-blue-600" />
                      <span>{t.subject}</span>
                    </div>
                    <span className="rounded-full bg-slate-100 dark:bg-slate-800 px-2.5 py-0.5 text-xs font-semibold">
                      {t.status}
                    </span>
                  </div>
                  <p className="text-xs text-[var(--text-secondary)]">{t.description}</p>
                  {t.adminResponse && (
                    <div className="rounded-xl bg-blue-50 dark:bg-blue-950/40 p-3 text-xs">
                      <strong className="text-blue-700 dark:text-blue-300">Admin Response: </strong>
                      <span>{t.adminResponse}</span>
                    </div>
                  )}
                </div>
              ))
            )}
          </div>
        </div>
      </div>
    </AppShell>
  );
}
