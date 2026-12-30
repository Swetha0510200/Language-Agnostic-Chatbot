import { useCallback, useEffect, useState } from 'react';
import {
  CheckCircle2,
  Database,
  Eye,
  FileText,
  RefreshCw,
  ShieldCheck,
  ShieldOff,
  Trash2,
  Upload,
} from 'lucide-react';
import api from '../../api/client';
import AdminLayout from '../../components/AdminLayout';

export default function AdminDocumentsPage() {
  const [docs, setDocs] = useState([]);
  const [languages, setLanguages] = useState([]);
  const [file, setFile] = useState(null);
  const [title, setTitle] = useState('');
  const [sourceOrganization, setSourceOrganization] = useState('');
  const [sourceUrl, setSourceUrl] = useState('');
  const [languageCode, setLanguageCode] = useState('en');
  const [category, setCategory] = useState('Education & Scholarships');
  const [verified, setVerified] = useState(true);
  const [uploading, setUploading] = useState(false);
  const [importingStarter, setImportingStarter] = useState(false);
  const [msg, setMsg] = useState('');
  const [err, setErr] = useState('');
  const [chunksModal, setChunksModal] = useState(null);
  const [chunks, setChunks] = useState([]);

  const loadDocs = useCallback(async () => {
    try {
      const { data } = await api.get('/admin/documents');
      setDocs(data);
    } catch (error) {
      setErr(error.friendlyMessage || 'Failed to load documents.');
    }
  }, []);

  useEffect(() => {
    loadDocs();
    api.get('/languages/public').then((r) => setLanguages(r.data)).catch(() => {});
  }, [loadDocs]);

  const handleUpload = async (e) => {
    e.preventDefault();
    if (!file) {
      setErr('Select a PDF or TXT document.');
      return;
    }
    setErr('');
    setMsg('');
    setUploading(true);
    try {
      const fd = new FormData();
      fd.append('file', file);
      if (title.trim()) fd.append('title', title.trim());
      if (sourceOrganization.trim()) fd.append('sourceOrganization', sourceOrganization.trim());
      if (sourceUrl.trim()) fd.append('sourceUrl', sourceUrl.trim());
      fd.append('languageCode', languageCode);
      fd.append('category', category);
      fd.append('verified', String(verified));

      await api.post('/admin/documents/upload', fd, { headers: { 'Content-Type': 'multipart/form-data' } });
      setFile(null);
      setTitle('');
      setSourceOrganization('');
      setSourceUrl('');
      setMsg('Document uploaded, extracted page-by-page, and indexed with semantic embeddings.');
      await loadDocs();
    } catch (error) {
      setErr(error.friendlyMessage || 'Document upload failed.');
    } finally {
      setUploading(false);
    }
  };

  const handleImportStarter = async () => {
    setErr('');
    setMsg('');
    setImportingStarter(true);
    try {
      const { data } = await api.post('/admin/documents/import-starter');
      setMsg(data.message);
      await loadDocs();
    } catch (error) {
      setErr(error.friendlyMessage || 'Failed to import starter knowledge base PDFs.');
    } finally {
      setImportingStarter(false);
    }
  };

  const toggleVerified = async (doc) => {
    try {
      await api.put(`/admin/documents/${doc.id}`, { verified: !doc.verified });
      await loadDocs();
    } catch (error) {
      setErr(error.friendlyMessage || 'Could not update verification flag.');
    }
  };

  const reindexDoc = async (doc) => {
    setErr('');
    setMsg('');
    try {
      await api.post(`/admin/documents/${doc.id}/reindex`);
      setMsg(`Re-indexed '${doc.title}' successfully.`);
      await loadDocs();
    } catch (error) {
      setErr(error.friendlyMessage || 'Could not re-index document.');
    }
  };

  const deleteDoc = async (id) => {
    try {
      await api.delete(`/admin/documents/${id}`);
      setMsg('Document deleted.');
      await loadDocs();
    } catch (error) {
      setErr(error.friendlyMessage || 'Failed to delete document.');
    }
  };

  const openChunks = async (doc) => {
    try {
      const { data } = await api.get(`/admin/documents/${doc.id}/chunks`);
      setChunks(data);
      setChunksModal(doc);
    } catch (error) {
      setErr(error.friendlyMessage || 'Failed to load document chunks.');
    }
  };

  const statusPill = (status) => {
    switch (status) {
      case 'INDEXED':
        return 'bg-emerald-50 dark:bg-emerald-950/60 text-emerald-700 dark:text-emerald-300';
      case 'PROCESSING':
      case 'UPLOADED':
        return 'bg-blue-50 dark:bg-blue-950/60 text-blue-700 dark:text-blue-300';
      case 'FAILED':
      default:
        return 'bg-red-50 dark:bg-red-950/60 text-red-700 dark:text-red-300';
    }
  };

  return (
    <AdminLayout
      title="Verified Knowledge Documents (Admin Only)"
      subtitle="Upload official Education & Scholarship PDFs, inspect extracted page sections, re-index, and manage verification."
    >
      {msg && (
        <div className="flex items-center gap-2 rounded-xl border border-emerald-200 dark:border-emerald-900 bg-emerald-50 dark:bg-emerald-950/50 p-3 text-sm text-emerald-700 dark:text-emerald-300">
          <CheckCircle2 className="h-4 w-4 shrink-0" />
          <span>{msg}</span>
        </div>
      )}
      {err && (
        <div className="rounded-xl border border-red-200 dark:border-red-900 bg-red-50 dark:bg-red-950/50 p-3 text-sm text-red-700 dark:text-red-300">
          {err}
        </div>
      )}

      <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-4">
        <div className="text-xs space-y-0.5">
          <p className="font-bold text-sm">Official Education & Government Scholarship Corpus</p>
          <p className="text-[var(--text-secondary)]">
            Import or verify the pre-packaged official NSP, PM-USP, PM-USHA, and UGC scholarship guideline PDFs (duplicates automatically skipped).
          </p>
        </div>
        <button
          type="button"
          onClick={handleImportStarter}
          disabled={importingStarter}
          className="inline-flex items-center gap-1.5 rounded-xl border border-blue-200 dark:border-blue-800 bg-blue-50 dark:bg-blue-950/50 px-3.5 py-2 text-xs font-semibold text-blue-700 dark:text-blue-300 hover:bg-blue-100 disabled:opacity-60"
        >
          <Database className="h-3.5 w-3.5" />
          <span>{importingStarter ? 'Importing PDFs...' : 'Import Starter PDFs'}</span>
        </button>
      </div>

      <form
        onSubmit={handleUpload}
        className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 space-y-4 shadow-xs"
      >
        <h2 className="text-base font-bold flex items-center gap-2">
          <Upload className="h-4.5 w-4.5 text-blue-600" /> Upload Verified Knowledge Source
        </h2>
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          <div>
            <label htmlFor="adm-title" className="block text-xs font-medium mb-1">
              Document Title
            </label>
            <input
              id="adm-title"
              type="text"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="Official Document Title"
              className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label htmlFor="adm-file" className="block text-xs font-medium mb-1">
              PDF or TXT File (max 20 MB) *
            </label>
            <input
              id="adm-file"
              type="file"
              accept=".pdf,.txt,.md"
              onChange={(e) => setFile(e.target.files?.[0] || null)}
              className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3 py-1.5 text-sm"
            />
          </div>
          <div>
            <label htmlFor="adm-org" className="block text-xs font-medium mb-1">
              Source Organization
            </label>
            <input
              id="adm-org"
              type="text"
              value={sourceOrganization}
              onChange={(e) => setSourceOrganization(e.target.value)}
              placeholder="e.g. Ministry of Education / UGC"
              className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label htmlFor="adm-url" className="block text-xs font-medium mb-1">
              Official Source URL (optional)
            </label>
            <input
              id="adm-url"
              type="url"
              value={sourceUrl}
              onChange={(e) => setSourceUrl(e.target.value)}
              placeholder="https://scholarships.gov.in"
              className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label htmlFor="adm-lang" className="block text-xs font-medium mb-1">
              Document Language
            </label>
            <select
              id="adm-lang"
              value={languageCode}
              onChange={(e) => setLanguageCode(e.target.value)}
              className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3 py-2 text-sm"
            >
              {languages.map((l) => (
                <option key={l.code} value={l.code}>
                  {l.name} ({l.nativeName})
                </option>
              ))}
            </select>
          </div>
          <div>
            <label htmlFor="adm-cat" className="block text-xs font-medium mb-1">
              Category
            </label>
            <input
              id="adm-cat"
              type="text"
              value={category}
              onChange={(e) => setCategory(e.target.value)}
              className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3 py-2 text-sm"
            />
          </div>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-3">
          <label className="inline-flex items-center gap-2 text-xs font-medium cursor-pointer">
            <input type="checkbox" checked={verified} onChange={(e) => setVerified(e.target.checked)} />
            <span>Mark immediately as Verified Official Source</span>
          </label>
          <button
            type="submit"
            disabled={uploading}
            className="inline-flex items-center gap-2 rounded-xl bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-60"
          >
            <Upload className="h-4 w-4" />
            <span>{uploading ? 'Extracting & Indexing...' : 'Upload & Index'}</span>
          </button>
        </div>
      </form>

      <div className="space-y-3">
        <div className="flex items-center justify-between text-xs text-[var(--text-secondary)]">
          <span>Indexed Knowledge Documents ({docs.length})</span>
        </div>
        {docs.map((doc) => (
          <div
            key={doc.id}
            className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-4"
          >
            <div className="min-w-0 space-y-1 flex-1">
              <div className="flex flex-wrap items-center gap-2">
                <FileText className="h-4 w-4 text-blue-600 shrink-0" />
                <span className="font-semibold text-sm">{doc.title}</span>
                <span className={`rounded-full px-2 py-0.5 text-[11px] font-semibold ${statusPill(doc.status)}`}>
                  {doc.status}
                </span>
                <span
                  className={`rounded-full px-2 py-0.5 text-[11px] font-semibold ${
                    doc.verified
                      ? 'bg-emerald-50 dark:bg-emerald-950/60 text-emerald-700 dark:text-emerald-300'
                      : 'bg-amber-50 dark:bg-amber-950/60 text-amber-700 dark:text-amber-300'
                  }`}
                >
                  {doc.verified ? 'Verified' : 'Unverified'}
                </span>
              </div>
              <p className="text-xs text-[var(--text-secondary)]">
                {doc.fileName} • {doc.totalPages} pages • {doc.totalChunks} chunks • {doc.languageCode.toUpperCase()}
                {doc.sourceOrganization ? ` • ${doc.sourceOrganization}` : ''}
              </p>
              {doc.errorMessage && (
                <p className="text-xs text-red-600 dark:text-red-400">Error: {doc.errorMessage}</p>
              )}
            </div>
            <div className="flex flex-wrap items-center gap-2">
              <button
                type="button"
                onClick={() => openChunks(doc)}
                className="inline-flex items-center gap-1 rounded-lg border border-[var(--border-subtle)] px-2.5 py-1.5 text-xs font-medium hover:bg-[var(--bg-elevated)]"
              >
                <Eye className="h-3.5 w-3.5" /> Chunks
              </button>
              <button
                type="button"
                onClick={() => reindexDoc(doc)}
                className="inline-flex items-center gap-1 rounded-lg border border-[var(--border-subtle)] px-2.5 py-1.5 text-xs font-medium hover:bg-[var(--bg-elevated)]"
              >
                <RefreshCw className="h-3.5 w-3.5" /> Re-index
              </button>
              <button
                type="button"
                onClick={() => toggleVerified(doc)}
                className="inline-flex items-center gap-1 rounded-lg border border-[var(--border-subtle)] px-2.5 py-1.5 text-xs font-medium hover:bg-[var(--bg-elevated)]"
              >
                {doc.verified ? <ShieldOff className="h-3.5 w-3.5 text-amber-500" /> : <ShieldCheck className="h-3.5 w-3.5 text-emerald-500" />}
                {doc.verified ? 'Unverify' : 'Verify'}
              </button>
              <button
                type="button"
                onClick={() => deleteDoc(doc.id)}
                className="inline-flex items-center gap-1 rounded-lg border border-[var(--border-subtle)] px-2.5 py-1.5 text-xs font-medium text-red-600 hover:bg-red-50 dark:hover:bg-red-950/40"
              >
                <Trash2 className="h-3.5 w-3.5" /> Delete
              </button>
            </div>
          </div>
        ))}
      </div>

      {chunksModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4">
          <div className="flex max-h-[85dvh] w-full max-w-2xl flex-col rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] shadow-xl">
            <div className="flex items-center justify-between border-b border-[var(--border-subtle)] px-5 py-3.5">
              <h2 className="text-base font-bold">{chunksModal.title} — Extracted Chunks</h2>
              <button
                type="button"
                onClick={() => setChunksModal(null)}
                className="rounded-lg border border-[var(--border-subtle)] px-3 py-1 text-xs font-semibold"
              >
                Close
              </button>
            </div>
            <div className="scroll-region flex-1 p-5 space-y-3">
              {chunks.map((c) => (
                <div key={c.id} className="rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-page)] p-3 text-xs space-y-1">
                  <div className="flex justify-between font-semibold text-blue-600 dark:text-blue-400">
                    <span>Chunk #{c.chunkIndex + 1}</span>
                    <span>Page {c.pageNumber}</span>
                  </div>
                  <p>{c.content}</p>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}
    </AdminLayout>
  );
}
