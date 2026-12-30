import { useEffect, useState } from 'react';
import { CheckCircle2, Save } from 'lucide-react';
import api from '../../api/client';
import AdminLayout from '../../components/AdminLayout';

export default function AdminSettingsPage() {
  const [settings, setSettings] = useState([]);
  const [values, setValues] = useState({});
  const [savedMsg, setSavedMsg] = useState('');

  useEffect(() => {
    api.get('/admin/settings').then((res) => {
      setSettings(res.data);
      const map = {};
      res.data.forEach((s) => {
        map[s.key] = s.value;
      });
      setValues(map);
    });
  }, []);

  const handleSave = async (e) => {
    e.preventDefault();
    setSavedMsg('');
    const { data } = await api.put('/admin/settings', { settings: values });
    setSettings(data);
    setSavedMsg('Chatbot behavior settings saved.');
  };

  return (
    <AdminLayout
      title="Chatbot Settings"
      subtitle="Control grounding confidence thresholds, user upload permissions, context window, and contradiction detection."
    >
      {savedMsg && (
        <div className="flex items-center gap-2 rounded-xl border border-emerald-200 dark:border-emerald-900 bg-emerald-50 dark:bg-emerald-950/50 p-3 text-sm text-emerald-700 dark:text-emerald-300">
          <CheckCircle2 className="h-4 w-4" />
          <span>{savedMsg}</span>
        </div>
      )}

      <form
        onSubmit={handleSave}
        className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-6 space-y-4"
      >
        {settings.map((s) => (
          <div key={s.key} className="grid gap-2 sm:grid-cols-12 sm:items-center border-b border-[var(--border-subtle)] pb-4 last:border-b-0 last:pb-0">
            <div className="sm:col-span-7">
              <label htmlFor={`set-${s.key}`} className="block text-sm font-semibold font-mono">
                {s.key}
              </label>
              <p className="text-xs text-[var(--text-secondary)]">{s.description}</p>
            </div>
            <div className="sm:col-span-5">
              {values[s.key] === 'true' || values[s.key] === 'false' ? (
                <select
                  id={`set-${s.key}`}
                  value={values[s.key]}
                  onChange={(e) => setValues((p) => ({ ...p, [s.key]: e.target.value }))}
                  className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3 py-2 text-sm"
                >
                  <option value="true">true</option>
                  <option value="false">false</option>
                </select>
              ) : (
                <input
                  id={`set-${s.key}`}
                  type="text"
                  value={values[s.key] ?? ''}
                  onChange={(e) => setValues((p) => ({ ...p, [s.key]: e.target.value }))}
                  className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3 py-2 text-sm"
                />
              )}
            </div>
          </div>
        ))}

        <button
          type="submit"
          className="inline-flex items-center gap-2 rounded-xl bg-blue-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-blue-700"
        >
          <Save className="h-4 w-4" /> Save Settings
        </button>
      </form>
    </AdminLayout>
  );
}
