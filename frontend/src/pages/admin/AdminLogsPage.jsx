import { useEffect, useState } from 'react';
import api from '../../api/client';
import AdminLayout from '../../components/AdminLayout';

export default function AdminLogsPage() {
  const [logs, setLogs] = useState([]);

  useEffect(() => {
    api.get('/admin/logs').then((r) => setLogs(r.data)).catch(() => {});
  }, []);

  return (
    <AdminLayout
      title="Conversation & System Activity Logs"
      subtitle="Chronological audit trail of logins, document uploads, queries, feedback, and configuration updates."
    >
      <div className="overflow-x-auto rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)]">
        <table className="w-full text-left text-xs">
          <thead>
            <tr className="border-b border-[var(--border-subtle)] text-[var(--text-secondary)]">
              <th className="p-3.5">Timestamp</th>
              <th className="p-3.5">Action</th>
              <th className="p-3.5">User</th>
              <th className="p-3.5">Entity</th>
              <th className="p-3.5">Details</th>
              <th className="p-3.5">Status</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-[var(--border-subtle)]">
            {logs.map((l) => (
              <tr key={l.id}>
                <td className="p-3.5 whitespace-nowrap text-[var(--text-secondary)]">
                  {new Date(l.createdAt).toLocaleString()}
                </td>
                <td className="p-3.5 font-semibold">{l.action}</td>
                <td className="p-3.5">{l.userEmail || 'system'}</td>
                <td className="p-3.5">
                  {l.entityType} {l.entityId ? `#${l.entityId}` : ''}
                </td>
                <td className="p-3.5 max-w-md">{l.details}</td>
                <td className="p-3.5">
                  <span className="rounded-full bg-emerald-50 dark:bg-emerald-950/60 px-2 py-0.5 font-semibold text-emerald-700 dark:text-emerald-300">
                    {l.status}
                  </span>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </AdminLayout>
  );
}
