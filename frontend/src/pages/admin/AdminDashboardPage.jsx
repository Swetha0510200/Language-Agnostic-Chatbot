import { useEffect, useState } from 'react';
import {
  AlertOctagon,
  CheckCircle2,
  Database,
  FileText,
  LifeBuoy,
  MessageSquare,
  ThumbsUp,
  Users,
} from 'lucide-react';
import api from '../../api/client';
import AdminLayout from '../../components/AdminLayout';

export default function AdminDashboardPage() {
  const [stats, setStats] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    api
      .get('/admin/dashboard')
      .then((res) => setStats(res.data))
      .catch((err) => setError(err.friendlyMessage || 'Failed to load admin analytics.'));
  }, []);

  const cards = stats
    ? [
        { label: 'Total Users', value: stats.totalUsers, sub: `${stats.activeUsers} active`, icon: Users, color: 'text-blue-600' },
        { label: 'Conversations', value: stats.totalConversations, sub: `${stats.totalUserMessages} user queries`, icon: MessageSquare, color: 'text-indigo-600' },
        { label: 'Verified Docs', value: stats.totalVerifiedDocuments, sub: `${stats.totalDocumentChunks} indexed chunks`, icon: FileText, color: 'text-emerald-600' },
        { label: 'Helpful Ratings', value: stats.helpfulFeedbackCount, sub: `${stats.notHelpfulFeedbackCount} not helpful • ${stats.reportedIncorrectCount} reported`, icon: ThumbsUp, color: 'text-teal-600' },
        { label: 'Verified FAQs', value: stats.totalFaqs, sub: 'Curated knowledge items', icon: Database, color: 'text-purple-600' },
        { label: 'Open Tickets', value: stats.openSupportRequests, sub: 'Human support queue', icon: LifeBuoy, color: 'text-amber-600' },
      ]
    : [];

  return (
    <AdminLayout
      title="Admin Dashboard"
      subtitle="System usage analytics, language distribution, external service health, and recent audit activity."
    >
      {error && (
        <div className="rounded-xl border border-red-200 dark:border-red-900 bg-red-50 dark:bg-red-950/50 p-3 text-sm text-red-700 dark:text-red-300">
          {error}
        </div>
      )}

      {!stats && !error ? (
        <div className="py-12 text-center text-sm text-[var(--text-secondary)]">Loading dashboard metrics...</div>
      ) : (
        stats && (
          <>
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {cards.map((c) => {
                const Icon = c.icon;
                return (
                  <div
                    key={c.label}
                    className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 shadow-xs"
                  >
                    <div className="flex items-center justify-between">
                      <span className="text-xs font-semibold uppercase tracking-wider text-[var(--text-secondary)]">
                        {c.label}
                      </span>
                      <Icon className={`h-5 w-5 ${c.color}`} />
                    </div>
                    <p className="mt-2 text-3xl font-extrabold">{c.value}</p>
                    <p className="mt-1 text-xs text-[var(--text-secondary)]">{c.sub}</p>
                  </div>
                );
              })}
            </div>

            <div className="grid gap-6 lg:grid-cols-2">
              <div className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 space-y-3">
                <h2 className="text-base font-bold">External Service Integrations</h2>
                <div className="space-y-2 text-xs">
                  <div className="flex items-center justify-between rounded-xl bg-[var(--bg-page)] p-3">
                    <span className="font-semibold">BHASHINI ULCA / Dhruva APIs</span>
                    {stats.systemStatus?.bhashiniConfigured ? (
                      <span className="inline-flex items-center gap-1 text-emerald-600 font-semibold">
                        <CheckCircle2 className="h-4 w-4" /> Configured
                      </span>
                    ) : (
                      <span className="inline-flex items-center gap-1 text-amber-600 font-semibold">
                        <AlertOctagon className="h-4 w-4" /> Not Configured (Local Fallback)
                      </span>
                    )}
                  </div>
                  <div className="flex items-center justify-between rounded-xl bg-[var(--bg-page)] p-3">
                    <span className="font-semibold">AI / LLM Provider ({stats.systemStatus?.llmProvider})</span>
                    {stats.systemStatus?.llmConfigured ? (
                      <span className="inline-flex items-center gap-1 text-emerald-600 font-semibold">
                        <CheckCircle2 className="h-4 w-4" /> {stats.systemStatus?.llmModel}
                      </span>
                    ) : (
                      <span className="inline-flex items-center gap-1 text-amber-600 font-semibold">
                        <AlertOctagon className="h-4 w-4" /> Verified Local RAG Mode
                      </span>
                    )}
                  </div>
                  <div className="flex items-center justify-between rounded-xl bg-[var(--bg-page)] p-3">
                    <span className="font-semibold">Web Search Provider ({stats.systemStatus?.webSearchProvider})</span>
                    {stats.systemStatus?.webSearchConfigured ? (
                      <span className="inline-flex items-center gap-1 text-emerald-600 font-semibold">
                        <CheckCircle2 className="h-4 w-4" /> Configured
                      </span>
                    ) : (
                      <span className="inline-flex items-center gap-1 text-amber-600 font-semibold">
                        <AlertOctagon className="h-4 w-4" /> Wikipedia Fallback Only
                      </span>
                    )}
                  </div>
                  <div className="flex items-center justify-between rounded-xl bg-[var(--bg-page)] p-3">
                    <span className="font-semibold">Image Vision Model</span>
                    {stats.systemStatus?.visionConfigured ? (
                      <span className="inline-flex items-center gap-1 text-emerald-600 font-semibold">
                        <CheckCircle2 className="h-4 w-4" /> {stats.systemStatus?.visionModel}
                      </span>
                    ) : (
                      <span className="inline-flex items-center gap-1 text-amber-600 font-semibold">
                        <AlertOctagon className="h-4 w-4" /> Text-Only (Set OLLAMA_VISION_MODEL)
                      </span>
                    )}
                  </div>
                  <p className="text-[var(--text-secondary)] pt-1">{stats.systemStatus?.message}</p>
                </div>
              </div>

              <div className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 space-y-3">
                <h2 className="text-base font-bold">Queries by Detected Language</h2>
                {Object.keys(stats.messagesByLanguage || {}).length === 0 ? (
                  <p className="text-xs text-[var(--text-secondary)] py-4">No user queries recorded yet.</p>
                ) : (
                  <div className="space-y-2.5">
                    {Object.entries(stats.messagesByLanguage).map(([lang, count]) => {
                      const pct = Math.max(8, Math.round((count / Math.max(1, stats.totalUserMessages)) * 100));
                      return (
                        <div key={lang} className="space-y-1">
                          <div className="flex justify-between text-xs font-medium">
                            <span>{lang.toUpperCase()}</span>
                            <span>{count} queries</span>
                          </div>
                          <div className="h-2 rounded-full bg-[var(--bg-elevated)] overflow-hidden">
                            <div className="h-full bg-blue-600 rounded-full" style={{ width: `${pct}%` }} />
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}
              </div>
            </div>

            <div className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 space-y-3">
              <h2 className="text-base font-bold">Recent System Activity</h2>
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead>
                    <tr className="border-b border-[var(--border-subtle)] text-[var(--text-secondary)]">
                      <th className="py-2 pr-3">Action</th>
                      <th className="py-2 pr-3">User</th>
                      <th className="py-2 pr-3">Details</th>
                      <th className="py-2">Time</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[var(--border-subtle)]">
                    {(stats.recentLogs || []).map((log) => (
                      <tr key={log.id}>
                        <td className="py-2 pr-3 font-semibold">{log.action}</td>
                        <td className="py-2 pr-3 text-[var(--text-secondary)]">{log.userEmail || 'system'}</td>
                        <td className="py-2 pr-3 max-w-md truncate">{log.details}</td>
                        <td className="py-2 text-[var(--text-secondary)] whitespace-nowrap">
                          {new Date(log.createdAt).toLocaleString()}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          </>
        )
      )}
    </AdminLayout>
  );
}
