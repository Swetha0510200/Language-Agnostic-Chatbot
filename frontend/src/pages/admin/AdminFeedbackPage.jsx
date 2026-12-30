import { useCallback, useEffect, useState } from 'react';
import { CheckCircle2, Flag, ThumbsDown, ThumbsUp } from 'lucide-react';
import api from '../../api/client';
import AdminLayout from '../../components/AdminLayout';

export default function AdminFeedbackPage() {
  const [items, setItems] = useState([]);
  const [filter, setFilter] = useState('ALL');
  const [notesMap, setNotesMap] = useState({});

  const load = useCallback(async () => {
    const { data } = await api.get('/admin/feedback');
    setItems(data);
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const updateStatus = async (id, adminStatus) => {
    await api.put(`/admin/feedback/${id}`, {
      adminStatus,
      adminNotes: notesMap[id] ?? '',
    });
    await load();
  };

  const filtered = items.filter((f) => {
    if (filter === 'REPORTED') return f.reportedIncorrect;
    if (filter === 'OPEN') return f.adminStatus === 'OPEN';
    if (filter === 'NOT_HELPFUL') return f.rating === 'NOT_HELPFUL';
    return true;
  });

  return (
    <AdminLayout
      title="User Feedback & Quality Review"
      subtitle="Inspect helpfulness ratings, reported inaccuracies, and resolve quality issues."
    >
      <div className="flex flex-wrap gap-2">
        {[
          { key: 'ALL', label: `All (${items.length})` },
          { key: 'OPEN', label: 'Open Review' },
          { key: 'REPORTED', label: 'Reported Incorrect' },
          { key: 'NOT_HELPFUL', label: 'Not Helpful' },
        ].map((tab) => (
          <button
            key={tab.key}
            type="button"
            onClick={() => setFilter(tab.key)}
            className={`rounded-xl px-3 py-1.5 text-xs font-semibold border transition ${
              filter === tab.key
                ? 'border-blue-600 bg-blue-600 text-white'
                : 'border-[var(--border-subtle)] bg-[var(--bg-surface)]'
            }`}
          >
            {tab.label}
          </button>
        ))}
      </div>

      <div className="space-y-4">
        {filtered.length === 0 ? (
          <div className="rounded-2xl border border-dashed border-[var(--border-subtle)] bg-[var(--bg-surface)] p-8 text-center text-sm text-[var(--text-secondary)]">
            No feedback entries match this filter.
          </div>
        ) : (
          filtered.map((f) => (
            <div key={f.id} className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex flex-wrap items-center gap-2 text-xs">
                  {f.rating === 'HELPFUL' ? (
                    <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 dark:bg-emerald-950/60 px-2.5 py-0.5 font-semibold text-emerald-700 dark:text-emerald-300">
                      <ThumbsUp className="h-3.5 w-3.5" /> Helpful
                    </span>
                  ) : (
                    <span className="inline-flex items-center gap-1 rounded-full bg-amber-50 dark:bg-amber-950/60 px-2.5 py-0.5 font-semibold text-amber-700 dark:text-amber-300">
                      <ThumbsDown className="h-3.5 w-3.5" /> Not Helpful
                    </span>
                  )}
                  {f.reportedIncorrect && (
                    <span className="inline-flex items-center gap-1 rounded-full bg-red-50 dark:bg-red-950/60 px-2.5 py-0.5 font-semibold text-red-700 dark:text-red-300">
                      <Flag className="h-3.5 w-3.5" /> Reported Incorrect
                    </span>
                  )}
                  <span className="text-[var(--text-secondary)]">by {f.userEmail}</span>
                </div>
                <span className="rounded-full bg-slate-100 dark:bg-slate-800 px-2.5 py-0.5 text-xs font-semibold">
                  {f.adminStatus}
                </span>
              </div>

              <div className="grid gap-3 md:grid-cols-2 text-xs">
                <div className="rounded-xl bg-[var(--bg-page)] p-3">
                  <p className="font-semibold text-[var(--text-secondary)] mb-1">User Question</p>
                  <p>{f.userQuestion || 'N/A'}</p>
                </div>
                <div className="rounded-xl bg-[var(--bg-page)] p-3">
                  <p className="font-semibold text-[var(--text-secondary)] mb-1">Assistant Response</p>
                  <p className="line-clamp-4">{f.botResponse}</p>
                </div>
              </div>

              {f.comment && (
                <p className="text-xs rounded-xl bg-amber-50/70 dark:bg-amber-950/30 p-3">
                  <strong>User Comment: </strong>
                  {f.comment}
                </p>
              )}

              <div className="flex flex-wrap items-center gap-2 pt-1">
                <input
                  type="text"
                  placeholder="Admin resolution notes..."
                  value={notesMap[f.id] ?? f.adminNotes ?? ''}
                  onChange={(e) => setNotesMap((p) => ({ ...p, [f.id]: e.target.value }))}
                  className="flex-1 min-w-[200px] rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-page)] px-3 py-1.5 text-xs"
                />
                <button
                  type="button"
                  onClick={() => updateStatus(f.id, 'REVIEWED')}
                  className="rounded-lg border border-[var(--border-subtle)] px-3 py-1.5 text-xs font-semibold hover:bg-[var(--bg-elevated)]"
                >
                  Mark Reviewed
                </button>
                <button
                  type="button"
                  onClick={() => updateStatus(f.id, 'RESOLVED')}
                  className="inline-flex items-center gap-1 rounded-lg bg-emerald-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-emerald-700"
                >
                  <CheckCircle2 className="h-3.5 w-3.5" /> Resolve
                </button>
              </div>
            </div>
          ))
        )}
      </div>
    </AdminLayout>
  );
}
