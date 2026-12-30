import { useEffect, useState } from 'react';
import { Brain, CheckCircle2, KeyRound, Plus, Save, ShieldAlert, Trash2 } from 'lucide-react';
import api from '../api/client';
import AppShell from '../components/AppShell';
import { useAuth } from '../context/AuthContext';
import { useTheme } from '../context/ThemeContext';

export default function ProfilePage() {
  const { user, updateUserState } = useAuth();
  const { preference, setPreference, systemDark } = useTheme();
  const [languages, setLanguages] = useState([]);
  const [memories, setMemories] = useState([]);
  const [newMemory, setNewMemory] = useState({ memoryKey: '', memoryValue: '' });
  const [profile, setProfile] = useState({
    fullName: user?.fullName || '',
    preferredLanguageCode: user?.preferredLanguageCode || 'en',
    secondaryLanguageCode: user?.secondaryLanguageCode || '',
    contextMemoryEnabled: user?.contextMemoryEnabled !== false,
  });
  const [passwords, setPasswords] = useState({ currentPassword: '', newPassword: '' });
  const [statusMsg, setStatusMsg] = useState('');
  const [errorMsg, setErrorMsg] = useState('');
  const [saving, setSaving] = useState(false);

  const loadMemories = () => {
    api.get('/memory').then((res) => setMemories(res.data || [])).catch(() => {});
  };

  useEffect(() => {
    api.get('/languages/public').then((res) => setLanguages(res.data)).catch(() => {});
    loadMemories();
  }, []);

  const handleAddMemory = async (e) => {
    e.preventDefault();
    if (!newMemory.memoryKey.trim() || !newMemory.memoryValue.trim()) return;
    setStatusMsg('');
    setErrorMsg('');
    try {
      await api.post('/memory', {
        key: newMemory.memoryKey.trim(),
        value: newMemory.memoryValue.trim(),
      });
      setNewMemory({ memoryKey: '', memoryValue: '' });
      loadMemories();
      setStatusMsg('Personal memory saved.');
    } catch (err) {
      setErrorMsg(err.friendlyMessage || 'Could not save personal memory.');
    }
  };

  const handleDeleteMemory = async (id) => {
    try {
      await api.delete(`/memory/${id}`);
      setMemories((prev) => prev.filter((m) => m.id !== id));
      setStatusMsg('Memory item deleted.');
    } catch (err) {
      setErrorMsg(err.friendlyMessage || 'Could not delete memory item.');
    }
  };

  const handleClearMemories = async () => {
    if (!window.confirm('Erase all saved personal memory facts?')) return;
    try {
      await api.delete('/memory');
      setMemories([]);
      setStatusMsg('All saved personal memories cleared.');
    } catch (err) {
      setErrorMsg(err.friendlyMessage || 'Could not clear memories.');
    }
  };

  const handleSaveProfile = async (e) => {
    e.preventDefault();
    setStatusMsg('');
    setErrorMsg('');
    setSaving(true);
    try {
      const { data } = await api.put('/user/profile', {
        fullName: profile.fullName,
        preferredLanguageCode: profile.preferredLanguageCode,
        secondaryLanguageCode: profile.secondaryLanguageCode || null,
        contextMemoryEnabled: profile.contextMemoryEnabled,
      });
      updateUserState(data);
      setStatusMsg('Profile and language preferences updated.');
    } catch (err) {
      setErrorMsg(err.friendlyMessage || 'Failed to update profile.');
    } finally {
      setSaving(false);
    }
  };

  const handlePasswordChange = async (e) => {
    e.preventDefault();
    setStatusMsg('');
    setErrorMsg('');
    if (passwords.newPassword.length < 8) {
      setErrorMsg('New password must be at least 8 characters.');
      return;
    }
    try {
      await api.post('/user/password', passwords);
      setPasswords({ currentPassword: '', newPassword: '' });
      setStatusMsg('Password changed successfully.');
    } catch (err) {
      setErrorMsg(err.friendlyMessage || 'Failed to change password.');
    }
  };

  const handleClearAllHistory = async () => {
    if (!window.confirm('Delete ALL your private conversations? This action cannot be undone.')) return;
    setStatusMsg('');
    setErrorMsg('');
    try {
      const { data } = await api.delete('/user/conversations');
      setStatusMsg(`Cleared ${data.deletedCount ?? 0} conversation(s) from your history.`);
    } catch (err) {
      setErrorMsg(err.friendlyMessage || 'Could not clear conversation history.');
    }
  };

  return (
    <AppShell>
      <div className="scroll-region flex-1 p-4 sm:p-8">
        <div className="mx-auto max-w-3xl space-y-6">
          <div>
            <h1 className="text-2xl font-bold tracking-tight">Profile & Language Preferences</h1>
            <p className="text-sm text-[var(--text-secondary)]">
              Manage your default chatbot language, side-by-side comparison language, theme, and password.
            </p>
          </div>

          {statusMsg && (
            <div className="flex items-center gap-2 rounded-xl border border-emerald-200 dark:border-emerald-900 bg-emerald-50 dark:bg-emerald-950/50 p-3 text-sm text-emerald-700 dark:text-emerald-300">
              <CheckCircle2 className="h-4 w-4 shrink-0" />
              <span>{statusMsg}</span>
            </div>
          )}

          {errorMsg && (
            <div className="rounded-xl border border-red-200 dark:border-red-900 bg-red-50 dark:bg-red-950/50 p-3 text-sm text-red-700 dark:text-red-300">
              {errorMsg}
            </div>
          )}

          <form
            onSubmit={handleSaveProfile}
            className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-6 space-y-4 shadow-xs"
          >
            <div className="flex items-center gap-2 text-base font-semibold">
              <UserCheck className="h-5 w-5 text-blue-600" />
              <span>Account & Language Settings</span>
            </div>

            <div>
              <label htmlFor="prof-email" className="block text-sm font-medium mb-1">
                Email Address
              </label>
              <input
                id="prof-email"
                type="email"
                disabled
                value={user?.email || ''}
                className="w-full rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-elevated)] px-3.5 py-2.5 text-sm opacity-80"
              />
            </div>

            <div>
              <label htmlFor="prof-name" className="block text-sm font-medium mb-1">
                Full Name
              </label>
              <input
                id="prof-name"
                type="text"
                required
                value={profile.fullName}
                onChange={(e) => setProfile((p) => ({ ...p, fullName: e.target.value }))}
                className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3.5 py-2.5 text-base"
              />
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              <div>
                <label htmlFor="prof-lang" className="block text-sm font-medium mb-1">
                  Primary Response Language
                </label>
                <select
                  id="prof-lang"
                  value={profile.preferredLanguageCode}
                  onChange={(e) => setProfile((p) => ({ ...p, preferredLanguageCode: e.target.value }))}
                  className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3 py-2.5 text-sm"
                >
                  {languages.map((l) => (
                    <option key={l.code} value={l.code}>
                      {l.name} ({l.nativeName})
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label htmlFor="prof-sec-lang" className="block text-sm font-medium mb-1">
                  Side-by-Side Comparison Language
                </label>
                <select
                  id="prof-sec-lang"
                  value={profile.secondaryLanguageCode}
                  onChange={(e) => setProfile((p) => ({ ...p, secondaryLanguageCode: e.target.value }))}
                  className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3 py-2.5 text-sm"
                >
                  <option value="">Disabled (Single Language)</option>
                  {languages
                    .filter((l) => l.code !== profile.preferredLanguageCode)
                    .map((l) => (
                      <option key={l.code} value={l.code}>
                        {l.name} ({l.nativeName})
                      </option>
                    ))}
                </select>
              </div>
            </div>

            <fieldset className="pt-2">
              <legend className="text-sm font-medium mb-2">Appearance Theme</legend>
              <div className="flex flex-wrap gap-3">
                {[
                  { value: 'system', label: `System (${systemDark ? 'Currently Dark' : 'Currently Light'})` },
                  { value: 'light', label: 'Light' },
                  { value: 'dark', label: 'Dark' },
                ].map((opt) => (
                  <label
                    key={opt.value}
                    className="inline-flex items-center gap-2 rounded-xl border border-[var(--border-subtle)] px-3 py-2 text-sm cursor-pointer"
                  >
                    <input
                      type="radio"
                      name="themePref"
                      value={opt.value}
                      checked={preference === opt.value}
                      onChange={() => setPreference(opt.value)}
                    />
                    <span>{opt.label}</span>
                  </label>
                ))}
              </div>
            </fieldset>

            <div className="rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-page)] p-3.5">
              <label className="flex items-start gap-2.5 text-sm cursor-pointer">
                <input
                  type="checkbox"
                  checked={profile.contextMemoryEnabled}
                  onChange={(e) => setProfile((p) => ({ ...p, contextMemoryEnabled: e.target.checked }))}
                  className="mt-1"
                />
                <span>
                  <strong className="block text-sm font-medium">Conversation Context Memory</strong>
                  <span className="text-xs text-[var(--text-secondary)]">
                    Allow the assistant to reference recent messages within the same chat for follow-up questions.
                    Turn off for isolated stateless prompts.
                  </span>
                </span>
              </label>
            </div>

            <button
              type="submit"
              disabled={saving}
              className="inline-flex items-center gap-2 rounded-xl bg-blue-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-60 transition"
            >
              <Save className="h-4 w-4" aria-hidden="true" />
              <span>{saving ? 'Saving...' : 'Save Preferences'}</span>
            </button>
          </form>

          <div className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-6 space-y-4 shadow-xs">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-2 text-base font-semibold">
                <Brain className="h-5 w-5 text-blue-600" aria-hidden="true" />
                <span>Saved Personal Memory (Cross-Chat)</span>
              </div>
              {memories.length > 0 && (
                <button
                  type="button"
                  onClick={handleClearMemories}
                  className="text-xs font-medium text-red-600 hover:underline"
                >
                  Clear All Memory
                </button>
              )}
            </div>
            <p className="text-xs text-[var(--text-secondary)]">
              Safe preferences remembered across New Chats (such as your preferred name or study focus). Sensitive items like passwords, Aadhaar, or OTPs are automatically blocked.
            </p>

            {memories.length === 0 ? (
              <p className="rounded-xl border border-dashed border-[var(--border-subtle)] p-3 text-xs text-[var(--text-secondary)]">
                No personal memory facts saved yet. Introduce yourself in chat (e.g. &quot;Hi, I am Swetha&quot;) or add a fact below.
              </p>
            ) : (
              <div className="space-y-2">
                {memories.map((mem) => (
                  <div
                    key={mem.id}
                    className="flex items-center justify-between gap-3 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-page)] px-3.5 py-2.5 text-sm"
                  >
                    <div className="min-w-0">
                      <span className="text-xs font-semibold uppercase tracking-wide text-blue-600 dark:text-blue-400">
                        {mem.key}
                      </span>
                      <p className="truncate text-sm">{mem.value}</p>
                    </div>
                    <button
                      type="button"
                      onClick={() => handleDeleteMemory(mem.id)}
                      className="rounded-lg p-1.5 text-slate-400 hover:text-red-500 transition"
                      aria-label={`Delete memory ${mem.key}`}
                    >
                      <Trash2 className="h-4 w-4" aria-hidden="true" />
                    </button>
                  </div>
                ))}
              </div>
            )}

            <form onSubmit={handleAddMemory} className="grid gap-2 sm:grid-cols-[1fr_1.5fr_auto] pt-1">
              <input
                type="text"
                value={newMemory.memoryKey}
                onChange={(e) => setNewMemory((p) => ({ ...p, memoryKey: e.target.value }))}
                placeholder="Key (e.g. study_goal)"
                aria-label="Memory key"
                className="rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3 py-2 text-sm"
              />
              <input
                type="text"
                value={newMemory.memoryValue}
                onChange={(e) => setNewMemory((p) => ({ ...p, memoryValue: e.target.value }))}
                placeholder="Value (e.g. Java Spring Boot interview prep)"
                aria-label="Memory value"
                className="rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3 py-2 text-sm"
              />
              <button
                type="submit"
                className="inline-flex items-center justify-center gap-1.5 rounded-xl bg-slate-900 dark:bg-blue-600 px-3.5 py-2 text-xs font-semibold text-white hover:opacity-90 transition"
              >
                <Plus className="h-3.5 w-3.5" aria-hidden="true" />
                <span>Add</span>
              </button>
            </form>
          </div>

          <div className="rounded-2xl border border-red-200 dark:border-red-900/60 bg-[var(--bg-surface)] p-6 space-y-3 shadow-xs">
            <div className="flex items-center gap-2 text-base font-semibold text-red-700 dark:text-red-400">
              <ShieldAlert className="h-5 w-5" aria-hidden="true" />
              <span>Privacy &amp; Data Controls</span>
            </div>
            <p className="text-xs text-[var(--text-secondary)]">
              Your conversations are private to your account. You can erase all saved conversations at any time.
            </p>
            <button
              type="button"
              onClick={handleClearAllHistory}
              className="inline-flex items-center gap-2 rounded-xl border border-red-300 dark:border-red-800 px-4 py-2 text-xs font-semibold text-red-600 dark:text-red-400 hover:bg-red-50 dark:hover:bg-red-950/40 transition"
            >
              <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Clear All Conversation History</span>
            </button>
          </div>

          <form
            onSubmit={handlePasswordChange}
            className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-6 space-y-4 shadow-xs"
          >
            <div className="flex items-center gap-2 text-base font-semibold">
              <KeyRound className="h-5 w-5 text-blue-600" />
              <span>Change Password</span>
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              <div>
                <label htmlFor="cur-pass" className="block text-sm font-medium mb-1">
                  Current Password
                </label>
                <input
                  id="cur-pass"
                  type="password"
                  required
                  value={passwords.currentPassword}
                  onChange={(e) => setPasswords((p) => ({ ...p, currentPassword: e.target.value }))}
                  className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3.5 py-2.5 text-base"
                />
              </div>

              <div>
                <label htmlFor="new-pass" className="block text-sm font-medium mb-1">
                  New Password (min 8 chars)
                </label>
                <input
                  id="new-pass"
                  type="password"
                  minLength={8}
                  required
                  value={passwords.newPassword}
                  onChange={(e) => setPasswords((p) => ({ ...p, newPassword: e.target.value }))}
                  className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3.5 py-2.5 text-base"
                />
              </div>
            </div>

            <button
              type="submit"
              className="inline-flex items-center gap-2 rounded-xl border border-[var(--border-subtle)] px-4 py-2.5 text-sm font-semibold hover:bg-[var(--bg-elevated)] transition"
            >
              Update Password
            </button>
          </form>
        </div>
      </div>
    </AppShell>
  );
}
