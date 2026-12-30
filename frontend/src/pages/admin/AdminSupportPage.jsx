import { useCallback, useEffect, useState } from 'react';
import { LifeBuoy, Send } from 'lucide-react';
import api from '../../api/client';
import AdminLayout from '../../components/AdminLayout';

export default function AdminSupportPage() {
  const [tickets, setTickets] = useState([]);
  const [responses, setResponses] = useState({});
  const [statuses, setStatuses] = useState({});

  const load = useCallback(async () => {
    const { data } = await api.get('/admin/support');
    setTickets(data);
  }, []);

  useEffect(() => {
    load().catch(() => {});
  }, [load]);

  const handleUpdate = async (ticket) => {
    await api.put(`/admin/support/${ticket.id}`, {
      status: statuses[ticket.id] || ticket.status,
      adminResponse: responses[ticket.id] ?? ticket.adminResponse ?? '',
    });
    await load();
  };

  return (
    <AdminLayout
      title="Support Escalation Queue"
      subtitle="Respond to user questions escalated from the chatbot and update ticket resolution status."
    >
      {tickets.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-[var(--border-subtle)] bg-[var(--bg-surface)] p-8 text-center text-sm text-[var(--text-secondary)]">
          No support requests yet.
        </div>
      ) : (
        <div className="space-y-4">
          {tickets.map((t) => (
            <div key={t.id} className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-2 font-bold text-sm">
                  <LifeBuoy className="h-4 w-4 text-blue-600" />
                  <span>{t.subject}</span>
                </div>
                <span className="text-xs text-[var(--text-secondary)]">
                  {t.userFullName} ({t.userEmail}) • Lang: {t.preferredLanguage.toUpperCase()}
                </span>
              </div>
              <p className="text-xs text-[var(--text-secondary)]">{t.description}</p>
              <div className="flex flex-wrap items-center gap-2">
                <select
                  value={statuses[t.id] || t.status}
                  onChange={(e) => setStatuses((p) => ({ ...p, [t.id]: e.target.value }))}
                  className="rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-page)] px-3 py-1.5 text-xs font-semibold"
                >
                  <option value="OPEN">OPEN</option>
                  <option value="IN_PROGRESS">IN_PROGRESS</option>
                  <option value="RESOLVED">RESOLVED</option>
                  <option value="CLOSED">CLOSED</option>
                </select>
                <input
                  type="text"
                  placeholder="Write official admin response..."
                  value={responses[t.id] ?? t.adminResponse ?? ''}
                  onChange={(e) => setResponses((p) => ({ ...p, [t.id]: e.target.value }))}
                  className="flex-1 min-w-[220px] rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-page)] px-3 py-1.5 text-xs"
                />
                <button
                  type="button"
                  onClick={() => handleUpdate(t)}
                  className="inline-flex items-center gap-1 rounded-xl bg-blue-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-blue-700"
                >
                  <Send className="h-3.5 w-3.5" /> Update
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </AdminLayout>
  );
}
