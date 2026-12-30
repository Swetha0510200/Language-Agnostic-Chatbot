import { useCallback, useEffect, useState } from 'react';
import { Globe, Plus } from 'lucide-react';
import api from '../../api/client';
import AdminLayout from '../../components/AdminLayout';

export default function AdminLanguagesPage() {
  const [languages, setLanguages] = useState([]);
  const [status, setStatus] = useState(null);
  const [form, setForm] = useState({
    code: '',
    name: '',
    nativeName: '',
    bcp47Tag: '',
    bhashiniCode: '',
    speechSupported: true,
    ttsSupported: true,
    active: true,
  });
  const [err, setErr] = useState('');

  const load = useCallback(async () => {
    const [langsRes, statusRes] = await Promise.all([
      api.get('/admin/languages'),
      api.get('/system/status'),
    ]);
    setLanguages(langsRes.data);
    setStatus(statusRes.data);
  }, []);

  useEffect(() => {
    load().catch(() => {});
  }, [load]);

  const toggleFlag = async (lang, field) => {
    await api.put(`/admin/languages/${lang.id}`, { [field]: !lang[field] });
    await load();
  };

  const handleCreate = async (e) => {
    e.preventDefault();
    setErr('');
    try {
      await api.post('/admin/languages', form);
      setForm({
        code: '',
        name: '',
        nativeName: '',
        bcp47Tag: '',
        bhashiniCode: '',
        speechSupported: true,
        ttsSupported: true,
        active: true,
      });
      await load();
    } catch (error) {
      setErr(error.friendlyMessage || 'Could not add language.');
    }
  };

  return (
    <AdminLayout
      title="Languages & Speech Services"
      subtitle="Configure supported languages, speech-to-text/TTS toggles, and inspect BHASHINI/LLM connectivity."
    >
      {status && (
        <div className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-4 text-xs space-y-1">
          <p className="font-semibold text-sm">Language & AI Provider Diagnostics</p>
          <p className="text-[var(--text-secondary)]">{status.message}</p>
        </div>
      )}

      {err && (
        <div className="rounded-xl border border-red-200 dark:border-red-900 bg-red-50 dark:bg-red-950/50 p-3 text-sm text-red-700 dark:text-red-300">
          {err}
        </div>
      )}

      <div className="overflow-x-auto rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)]">
        <table className="w-full text-left text-xs sm:text-sm">
          <thead>
            <tr className="border-b border-[var(--border-subtle)] text-xs text-[var(--text-secondary)]">
              <th className="p-3.5">Code</th>
              <th className="p-3.5">Language</th>
              <th className="p-3.5">BCP-47</th>
              <th className="p-3.5">Bhashini</th>
              <th className="p-3.5">Speech In</th>
              <th className="p-3.5">Voice Out</th>
              <th className="p-3.5">Active</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-[var(--border-subtle)]">
            {languages.map((l) => (
              <tr key={l.id}>
                <td className="p-3.5 font-mono font-semibold uppercase">{l.code}</td>
                <td className="p-3.5">
                  <span className="font-semibold">{l.name}</span>{' '}
                  <span className="text-[var(--text-secondary)]">({l.nativeName})</span>
                </td>
                <td className="p-3.5 font-mono text-xs">{l.bcp47Tag}</td>
                <td className="p-3.5 font-mono text-xs">{l.bhashiniCode}</td>
                <td className="p-3.5">
                  <button
                    type="button"
                    onClick={() => toggleFlag(l, 'speechSupported')}
                    className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                      l.speechSupported ? 'bg-emerald-100 text-emerald-800' : 'bg-slate-200 text-slate-600'
                    }`}
                  >
                    {l.speechSupported ? 'Enabled' : 'Off'}
                  </button>
                </td>
                <td className="p-3.5">
                  <button
                    type="button"
                    onClick={() => toggleFlag(l, 'ttsSupported')}
                    className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                      l.ttsSupported ? 'bg-emerald-100 text-emerald-800' : 'bg-slate-200 text-slate-600'
                    }`}
                  >
                    {l.ttsSupported ? 'Enabled' : 'Off'}
                  </button>
                </td>
                <td className="p-3.5">
                  <button
                    type="button"
                    onClick={() => toggleFlag(l, 'active')}
                    className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                      l.active ? 'bg-blue-600 text-white' : 'bg-slate-200 text-slate-700'
                    }`}
                  >
                    {l.active ? 'Active' : 'Inactive'}
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <form
        onSubmit={handleCreate}
        className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 space-y-4"
      >
        <h2 className="text-base font-bold flex items-center gap-2">
          <Globe className="h-4.5 w-4.5 text-blue-600" /> Add Supported Language
        </h2>
        <div className="grid gap-3 sm:grid-cols-5">
          <input
            type="text"
            required
            placeholder="Code (e.g. kn)"
            value={form.code}
            onChange={(e) => setForm((p) => ({ ...p, code: e.target.value }))}
            className="rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3 py-2 text-xs"
          />
          <input
            type="text"
            required
            placeholder="Name (e.g. Kannada)"
            value={form.name}
            onChange={(e) => setForm((p) => ({ ...p, name: e.target.value }))}
            className="rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3 py-2 text-xs"
          />
          <input
            type="text"
            required
            placeholder="Native (e.g. ಕನ್ನಡ)"
            value={form.nativeName}
            onChange={(e) => setForm((p) => ({ ...p, nativeName: e.target.value }))}
            className="rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3 py-2 text-xs"
          />
          <input
            type="text"
            required
            placeholder="BCP-47 (kn-IN)"
            value={form.bcp47Tag}
            onChange={(e) => setForm((p) => ({ ...p, bcp47Tag: e.target.value }))}
            className="rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3 py-2 text-xs"
          />
          <input
            type="text"
            required
            placeholder="Bhashini Code (kn)"
            value={form.bhashiniCode}
            onChange={(e) => setForm((p) => ({ ...p, bhashiniCode: e.target.value }))}
            className="rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3 py-2 text-xs"
          />
        </div>
        <button
          type="submit"
          className="inline-flex items-center gap-1.5 rounded-xl bg-blue-600 px-4 py-2 text-xs font-semibold text-white hover:bg-blue-700"
        >
          <Plus className="h-4 w-4" /> Add Language
        </button>
      </form>
    </AdminLayout>
  );
}
