import { useCallback, useEffect, useState } from 'react';
import { Shield, UserCheck, UserX } from 'lucide-react';
import api from '../../api/client';
import AdminLayout from '../../components/AdminLayout';
import { useAuth } from '../../context/AuthContext';

export default function AdminUsersPage() {
  const { user: currentUser } = useAuth();
  const [users, setUsers] = useState([]);
  const [search, setSearch] = useState('');
  const [error, setError] = useState('');

  const loadUsers = useCallback(async () => {
    try {
      const { data } = await api.get('/admin/users');
      setUsers(data);
    } catch (err) {
      setError(err.friendlyMessage || 'Failed to load users.');
    }
  }, []);

  useEffect(() => {
    loadUsers();
  }, [loadUsers]);

  const toggleStatus = async (u) => {
    setError('');
    try {
      await api.patch(`/admin/users/${u.id}/status`, { enabled: !u.enabled });
      await loadUsers();
    } catch (err) {
      setError(err.friendlyMessage || 'Could not update user status.');
    }
  };

  const toggleAdminRole = async (u) => {
    setError('');
    const isAdmin = u.roles.includes('ROLE_ADMIN');
    const nextRoles = isAdmin ? ['ROLE_USER'] : ['ROLE_USER', 'ROLE_ADMIN'];
    try {
      await api.put(`/admin/users/${u.id}/roles`, { roles: nextRoles });
      await loadUsers();
    } catch (err) {
      setError(err.friendlyMessage || 'Could not update user roles.');
    }
  };

  const filtered = users.filter(
    (u) =>
      u.fullName.toLowerCase().includes(search.toLowerCase()) ||
      u.email.toLowerCase().includes(search.toLowerCase())
  );

  return (
    <AdminLayout
      title="User Management"
      subtitle="Manage registered user accounts, preferred languages, account status, and role-based privileges."
    >
      {error && (
        <div className="rounded-xl border border-red-200 dark:border-red-900 bg-red-50 dark:bg-red-950/50 p-3 text-sm text-red-700 dark:text-red-300">
          {error}
        </div>
      )}

      <div className="flex flex-wrap items-center justify-between gap-3">
        <input
          type="search"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          placeholder="Search users by name or email..."
          className="w-full sm:w-80 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3.5 py-2 text-sm"
        />
        <span className="text-xs text-[var(--text-secondary)]">{filtered.length} user(s)</span>
      </div>

      <div className="overflow-x-auto rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)]">
        <table className="w-full text-left text-xs sm:text-sm">
          <thead>
            <tr className="border-b border-[var(--border-subtle)] text-xs text-[var(--text-secondary)]">
              <th className="p-3.5">Name</th>
              <th className="p-3.5">Email</th>
              <th className="p-3.5">Language</th>
              <th className="p-3.5">Roles</th>
              <th className="p-3.5">Status</th>
              <th className="p-3.5 text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-[var(--border-subtle)]">
            {filtered.map((u) => {
              const isSelf = u.id === currentUser?.id;
              const hasAdmin = u.roles.includes('ROLE_ADMIN');
              return (
                <tr key={u.id}>
                  <td className="p-3.5 font-semibold">{u.fullName}</td>
                  <td className="p-3.5 text-[var(--text-secondary)]">{u.email}</td>
                  <td className="p-3.5 uppercase">{u.preferredLanguageCode}</td>
                  <td className="p-3.5">
                    <div className="flex flex-wrap gap-1">
                      {u.roles.map((r) => (
                        <span
                          key={r}
                          className={`rounded-full px-2 py-0.5 text-[11px] font-semibold ${
                            r === 'ROLE_ADMIN'
                              ? 'bg-purple-100 dark:bg-purple-950/60 text-purple-700 dark:text-purple-300'
                              : 'bg-slate-100 dark:bg-slate-800 text-slate-700 dark:text-slate-300'
                          }`}
                        >
                          {r.replace('ROLE_', '')}
                        </span>
                      ))}
                    </div>
                  </td>
                  <td className="p-3.5">
                    <span
                      className={`inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-[11px] font-semibold ${
                        u.enabled
                          ? 'bg-emerald-50 dark:bg-emerald-950/60 text-emerald-700 dark:text-emerald-300'
                          : 'bg-red-50 dark:bg-red-950/60 text-red-700 dark:text-red-300'
                      }`}
                    >
                      {u.enabled ? 'Active' : 'Disabled'}
                    </span>
                  </td>
                  <td className="p-3.5 text-right space-x-2 whitespace-nowrap">
                    <button
                      type="button"
                      disabled={isSelf}
                      onClick={() => toggleAdminRole(u)}
                      className="inline-flex items-center gap-1 rounded-lg border border-[var(--border-subtle)] px-2.5 py-1 text-xs font-medium hover:bg-[var(--bg-elevated)] disabled:opacity-40"
                    >
                      <Shield className="h-3.5 w-3.5" />
                      {hasAdmin ? 'Demote' : 'Make Admin'}
                    </button>
                    <button
                      type="button"
                      disabled={isSelf}
                      onClick={() => toggleStatus(u)}
                      className="inline-flex items-center gap-1 rounded-lg border border-[var(--border-subtle)] px-2.5 py-1 text-xs font-medium hover:bg-[var(--bg-elevated)] disabled:opacity-40"
                    >
                      {u.enabled ? <UserX className="h-3.5 w-3.5 text-red-500" /> : <UserCheck className="h-3.5 w-3.5 text-emerald-500" />}
                      {u.enabled ? 'Disable' : 'Enable'}
                    </button>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
    </AdminLayout>
  );
}
