import { useCallback, useEffect, useState } from 'react';
import { ExternalLink, Plus, Trash2 } from 'lucide-react';
import api from '../../api/client';
import AdminLayout from '../../components/AdminLayout';

export default function AdminFaqsPage() {
  const [faqs, setFaqs] = useState([]);
  const [languages, setLanguages] = useState([]);
  const [form, setForm] = useState({
    question: '',
    answer: '',
    languageCode: 'en',
    sourceName: '',
    sourceUrl: '',
    category: 'General',
    verified: true,
    active: true,
  });

  const load = useCallback(async () => {
    const [faqRes, langRes] = await Promise.all([
      api.get('/admin/faqs'),
      api.get('/languages/public'),
    ]);
    setFaqs(faqRes.data);
    setLanguages(langRes.data);
  }, []);

  useEffect(() => {
    load().catch(() => {});
  }, [load]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    await api.post('/admin/faqs', form);
    setForm({
      question: '',
      answer: '',
      languageCode: 'en',
      sourceName: '',
      sourceUrl: '',
      category: 'General',
      verified: true,
      active: true,
    });
    await load();
  };

  const handleDelete = async (id) => {
    await api.delete(`/admin/faqs/${id}`);
    await load();
  };

  return (
    <AdminLayout
      title="Verified FAQs & Official Sources"
      subtitle="Curate verified question-answer entries and official source links used directly during retrieval."
    >
      <form
        onSubmit={handleSubmit}
        className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 space-y-4"
      >
        <h2 className="text-base font-bold flex items-center gap-2">
          <Plus className="h-4.5 w-4.5 text-blue-600" /> Add Verified FAQ Entry
        </h2>
        <div className="grid gap-3 sm:grid-cols-3">
          <div>
            <label htmlFor="faq-lang" className="block text-xs font-medium mb-1">
              Language
            </label>
            <select
              id="faq-lang"
              value={form.languageCode}
              onChange={(e) => setForm((p) => ({ ...p, languageCode: e.target.value }))}
              className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3 py-2 text-sm"
            >
              {languages.map((l) => (
                <option key={l.code} value={l.code}>
                  {l.name}
                </option>
              ))}
            </select>
          </div>
          <div>
            <label htmlFor="faq-src" className="block text-xs font-medium mb-1">
              Official Source Name
            </label>
            <input
              id="faq-src"
              type="text"
              value={form.sourceName}
              onChange={(e) => setForm((p) => ({ ...p, sourceName: e.target.value }))}
              placeholder="e.g. Official Academic Circular"
              className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label htmlFor="faq-url" className="block text-xs font-medium mb-1">
              Source URL (optional)
            </label>
            <input
              id="faq-url"
              type="url"
              value={form.sourceUrl}
              onChange={(e) => setForm((p) => ({ ...p, sourceUrl: e.target.value }))}
              placeholder="https://..."
              className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3 py-2 text-sm"
            />
          </div>
        </div>
        <div>
          <label htmlFor="faq-q" className="block text-xs font-medium mb-1">
            Question *
          </label>
          <input
            id="faq-q"
            type="text"
            required
            value={form.question}
            onChange={(e) => setForm((p) => ({ ...p, question: e.target.value }))}
            className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3 py-2 text-sm"
          />
        </div>
        <div>
          <label htmlFor="faq-a" className="block text-xs font-medium mb-1">
            Verified Answer *
          </label>
          <textarea
            id="faq-a"
            rows={3}
            required
            value={form.answer}
            onChange={(e) => setForm((p) => ({ ...p, answer: e.target.value }))}
            className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] p-3 text-sm"
          />
        </div>
        <button
          type="submit"
          className="rounded-xl bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700"
        >
          Save Verified FAQ
        </button>
      </form>

      <div className="space-y-3">
        {faqs.map((faq) => (
          <div
            key={faq.id}
            className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-4 flex items-start justify-between gap-4"
          >
            <div className="space-y-1 text-xs">
              <div className="flex items-center gap-2">
                <span className="rounded bg-blue-50 dark:bg-blue-950/60 px-2 py-0.5 font-semibold text-blue-700 dark:text-blue-300 uppercase">
                  {faq.languageCode}
                </span>
                <span className="font-bold text-sm">{faq.question}</span>
              </div>
              <p className="text-[var(--text-secondary)] leading-relaxed">{faq.answer}</p>
              {faq.sourceName && (
                <p className="text-[11px] text-slate-500">
                  Source: {faq.sourceName}{' '}
                  {faq.sourceUrl && (
                    <a href={faq.sourceUrl} target="_blank" rel="noreferrer" className="text-blue-600 inline-flex items-center gap-0.5 hover:underline">
                      Link <ExternalLink className="h-3 w-3" />
                    </a>
                  )}
                </p>
              )}
            </div>
            <button
              type="button"
              onClick={() => handleDelete(faq.id)}
              className="rounded-lg border border-[var(--border-subtle)] p-2 text-red-600 hover:bg-red-50 dark:hover:bg-red-950/40"
              aria-label="Delete FAQ"
            >
              <Trash2 className="h-4 w-4" />
            </button>
          </div>
        ))}
      </div>
    </AdminLayout>
  );
}
