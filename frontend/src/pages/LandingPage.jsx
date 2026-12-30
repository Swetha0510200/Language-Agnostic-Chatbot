import { Link } from 'react-router-dom';
import {
  ArrowRight,
  Bot,
  Calculator,
  CheckCircle2,
  Code2,
  FileText,
  Globe,
  Languages,
  Mic,
  Moon,
  Paperclip,
  ShieldCheck,
  Sparkles,
  Sun,
} from 'lucide-react';
import { useEffect, useState } from 'react';
import api from '../api/client';
import { LANGUAGE_LABELS } from '../components/LanguageBadge';
import { useAuth } from '../context/AuthContext';
import { useTheme } from '../context/ThemeContext';

export default function LandingPage() {
  const { user, isAdmin } = useAuth();
  const { isDark, toggleQuick } = useTheme();
  const [languages, setLanguages] = useState([]);
  const [status, setStatus] = useState(null);

  useEffect(() => {
    api.get('/languages/public').then((r) => setLanguages(r.data)).catch(() => {});
    api.get('/system/status').then((r) => setStatus(r.data)).catch(() => {});
  }, []);

  const displayLanguages = (languages.length > 0
    ? languages
    : [
        { code: 'en', name: 'English', nativeName: 'English' },
        { code: 'ta', name: 'Tamil', nativeName: 'தமிழ்' },
        { code: 'hi', name: 'Hindi', nativeName: 'हिन्दी' },
        { code: 'te', name: 'Telugu', nativeName: 'తెలుగు' },
        { code: 'ml', name: 'Malayalam', nativeName: 'മലയാളം' },
      ]
  ).map((l) => {
    const fb = LANGUAGE_LABELS[l.code?.toLowerCase()];
    const cleanNative = l.nativeName && !l.nativeName.includes('?') ? l.nativeName : fb?.native || l.name;
    return { ...l, nativeName: cleanNative };
  });

  const capabilities = [
    {
      icon: Sparkles,
      title: 'Conversational AI Assistant',
      desc: status?.llmConfigured
        ? `Powered by ${status.llmProvider} (${status.llmModel}) for everyday questions, writing, summaries, and multi-turn follow-ups.`
        : 'Supports general AI providers (Ollama, Gemini, OpenAI, Groq) alongside structured local document question answering.',
      enabled: Boolean(status?.llmConfigured),
      badge: status?.llmConfigured ? `${status.llmProvider} • ${status.llmModel}` : 'Configurable',
    },
    {
      icon: Code2,
      title: 'Coding & Mathematics',
      desc: 'Generate, explain, and debug code in Python, Java, JavaScript, or SQL, plus deterministic calculation verification.',
      enabled: true,
      badge: 'Enabled',
    },
    {
      icon: FileText,
      title: 'Document Intelligence & Verified RAG',
      desc: 'Answers scholarship and institutional questions with page numbers from indexed PDFs, plus private user file Q&A.',
      enabled: true,
      badge: '10 Official PDFs + User Upload',
    },
    {
      icon: Languages,
      title: 'Multilingual Chat & Language Detection',
      desc: 'Ask in English, Tamil, Hindi, Telugu, Malayalam, or mixed queries and switch response languages anytime.',
      enabled: true,
      badge: '5 Active Languages',
    },
    {
      icon: Mic,
      title: 'Voice Input & Audio Playback',
      desc: 'Browser Web Speech microphone dictation and Play / Pause / Stop speech playback controls for supported languages.',
      enabled: true,
      badge: status?.bhashiniConfigured ? 'BHASHINI + Browser' : 'Browser Speech API',
    },
    {
      icon: Globe,
      title: 'Web Search Integration',
      desc: status?.webSearchConfigured
        ? `Live web search active via ${status.webSearchProvider} with clickable source links.`
        : 'Configurable Tavily / Serper web search integration (uses Wikipedia encyclopedic fallback when no search key is set).',
      enabled: Boolean(status?.webSearchConfigured),
      badge: status?.webSearchConfigured ? `${status.webSearchProvider} Active` : 'Key Optional',
    },
  ];

  return (
    <div className="min-h-dvh bg-[var(--bg-page)] text-[var(--text-primary)] flex flex-col">
      {/* Header */}
      <header className="sticky top-0 z-30 border-b border-[var(--border-subtle)] bg-[var(--bg-surface)]/90 backdrop-blur-md">
        <div className="mx-auto flex max-w-6xl items-center justify-between px-4 py-3.5 sm:px-6">
          <div className="flex items-center gap-2.5">
            <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-blue-600 text-white shadow-sm">
              <Bot className="h-5 w-5" aria-hidden="true" />
            </div>
            <div>
              <span className="text-base font-bold tracking-tight">Language Agnostic Chatbot</span>
              <span className="hidden sm:block text-[11px] text-[var(--text-secondary)]">
                Multilingual AI Assistant &amp; Verified Document Search
              </span>
            </div>
          </div>

          <div className="flex items-center gap-2.5">
            <button
              type="button"
              onClick={toggleQuick}
              className="rounded-xl border border-[var(--border-subtle)] p-2 text-[var(--text-secondary)] hover:bg-[var(--bg-elevated)] transition"
              aria-label={isDark ? 'Switch to light theme' : 'Switch to dark theme'}
            >
              {isDark ? <Sun className="h-4 w-4" aria-hidden="true" /> : <Moon className="h-4 w-4" aria-hidden="true" />}
            </button>
            {user ? (
              <div className="flex items-center gap-2">
                {isAdmin && (
                  <Link
                    to="/admin"
                    className="rounded-xl border border-[var(--border-subtle)] px-3.5 py-2 text-sm font-semibold hover:bg-[var(--bg-elevated)] transition"
                  >
                    Admin Console
                  </Link>
                )}
                <Link
                  to="/chat"
                  className="inline-flex items-center gap-1.5 rounded-xl bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700 transition"
                >
                  Open Chat <ArrowRight className="h-4 w-4" aria-hidden="true" />
                </Link>
              </div>
            ) : (
              <div className="flex items-center gap-2">
                <Link
                  to="/login"
                  className="rounded-xl border border-[var(--border-subtle)] px-3.5 py-2 text-sm font-semibold hover:bg-[var(--bg-elevated)] transition"
                >
                  Sign In
                </Link>
                <Link
                  to="/register"
                  className="inline-flex items-center gap-1.5 rounded-xl bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700 transition"
                >
                  Create Account <ArrowRight className="h-4 w-4" aria-hidden="true" />
                </Link>
              </div>
            )}
          </div>
        </div>
      </header>

      {/* Hero Section */}
      <main className="flex-1">
        <section className="mx-auto max-w-6xl px-4 pt-12 pb-10 sm:px-6 lg:pt-16">
          <div className="grid gap-10 lg:grid-cols-12 lg:items-center">
            <div className="lg:col-span-7 space-y-6">
              <div className="inline-flex items-center gap-2 rounded-full border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3.5 py-1 text-xs font-medium text-[var(--text-secondary)]">
                <span
                  className={`h-2 w-2 rounded-full ${
                    status?.llmConfigured ? 'bg-emerald-500' : 'bg-blue-500'
                  }`}
                />
                <span>
                  {status?.llmConfigured
                    ? `AI Engine Connected: ${status.llmProvider} (${status.llmModel})`
                    : 'Verified Document Retrieval & Configurable AI'}
                </span>
              </div>

              <h1 className="text-3xl font-extrabold tracking-tight sm:text-5xl leading-[1.12]">
                Your intelligent assistant,
                <span className="block text-blue-600 dark:text-blue-400">
                  fluent across languages.
                </span>
              </h1>

              <p className="max-w-2xl text-base sm:text-lg text-[var(--text-secondary)] leading-relaxed">
                Chat naturally for coding help, mathematics, writing, everyday questions, or verified scholarship
                PDF answers with exact page citations — in English, Tamil, Hindi, Telugu, or Malayalam.
              </p>

              <div className="flex flex-wrap gap-3">
                <Link
                  to={user ? '/chat' : '/register'}
                  className="inline-flex items-center gap-2 rounded-xl bg-blue-600 px-5 py-3 text-sm font-semibold text-white shadow-sm hover:bg-blue-700 transition"
                >
                  {user ? 'Start a New Chat' : 'Get Started Free'}
                  <ArrowRight className="h-4 w-4" aria-hidden="true" />
                </Link>
                <Link
                  to="/login"
                  className="inline-flex items-center gap-2 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-5 py-3 text-sm font-semibold hover:bg-[var(--bg-elevated)] transition"
                >
                  Sign In
                </Link>
              </div>

              <div className="pt-1">
                <p className="text-xs font-semibold uppercase tracking-wider text-[var(--text-secondary)] mb-2.5">
                  Supported Languages
                </p>
                <div className="flex flex-wrap gap-2">
                  {displayLanguages.map((lang) => (
                    <span
                      key={lang.code}
                      className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 py-1.5 text-xs font-medium"
                    >
                      <CheckCircle2 className="h-3.5 w-3.5 text-emerald-500" aria-hidden="true" />
                      <span>{lang.name}</span>
                      <span className="text-[var(--text-secondary)]">({lang.nativeName})</span>
                    </span>
                  ))}
                </div>
              </div>
            </div>

            {/* Clean ChatGPT-style Conversation Preview */}
            <div className="lg:col-span-5">
              <div className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 shadow-lg space-y-4">
                <div className="flex items-center justify-between border-b border-[var(--border-subtle)] pb-3">
                  <div className="flex items-center gap-2">
                    <Bot className="h-4 w-4 text-blue-600" aria-hidden="true" />
                    <span className="text-xs font-semibold">Assistant Preview</span>
                  </div>
                  <span className="rounded-md bg-[var(--bg-elevated)] px-2 py-0.5 text-[11px] font-medium text-[var(--text-secondary)]">
                    {status?.llmConfigured ? status.llmModel : 'Local RAG'}
                  </span>
                </div>

                <div className="space-y-3 text-xs">
                  <div className="flex justify-end">
                    <div className="rounded-2xl rounded-br-sm bg-blue-600 px-3.5 py-2 text-white max-w-[85%]">
                      Explain binary search in Python in 2 lines.
                    </div>
                  </div>
                  <div className="rounded-2xl rounded-bl-sm border border-[var(--border-subtle)] bg-[var(--bg-page)] p-3 space-y-1.5">
                    <div className="flex items-center gap-1.5 text-[10px] font-semibold text-purple-600 dark:text-purple-400">
                      <Sparkles className="h-3 w-3" aria-hidden="true" /> AI Assistant • English
                    </div>
                    <p className="text-[var(--text-primary)] leading-relaxed">
                      Binary search halves a sorted list repeatedly until the target matches the middle item in O(log n) time. Use two pointers (`low`, `high`) updated by comparing `arr[mid]` with the target.
                    </p>
                  </div>

                  <div className="flex justify-end">
                    <div className="rounded-2xl rounded-br-sm bg-blue-600 px-3.5 py-2 text-white max-w-[85%]">
                      PM-USP scholarship eligibility?
                    </div>
                  </div>
                  <div className="rounded-2xl rounded-bl-sm border border-[var(--border-subtle)] bg-[var(--bg-page)] p-3 space-y-1.5">
                    <div className="flex items-center gap-1.5 text-[10px] font-semibold text-emerald-600 dark:text-emerald-400">
                      <ShieldCheck className="h-3 w-3" aria-hidden="true" /> Verified Knowledge Base • Page 1
                    </div>
                    <p className="text-[var(--text-primary)] leading-relaxed">
                      Students above the 80th percentile in Class 12 pursuing regular degree courses within the annual family income ceiling qualify.
                    </p>
                  </div>
                </div>

                <div className="flex items-center justify-between border-t border-[var(--border-subtle)] pt-3 text-[11px] text-[var(--text-secondary)]">
                  <span className="inline-flex items-center gap-1">
                    <Paperclip className="h-3 w-3" aria-hidden="true" /> File Q&amp;A
                  </span>
                  <span className="inline-flex items-center gap-1">
                    <Calculator className="h-3 w-3" aria-hidden="true" /> Math Solver
                  </span>
                  <span className="inline-flex items-center gap-1">
                    <Mic className="h-3 w-3" aria-hidden="true" /> Voice I/O
                  </span>
                </div>
              </div>
            </div>
          </div>
        </section>

        {/* Capabilities Grid */}
        <section className="mx-auto max-w-6xl px-4 py-10 sm:px-6">
          <div className="mb-7">
            <h2 className="text-2xl font-bold tracking-tight">Capabilities &amp; System Status</h2>
            <p className="mt-1 text-sm text-[var(--text-secondary)]">
              Live status reflects the active backend configuration.
            </p>
          </div>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {capabilities.map((cap) => {
              const Icon = cap.icon;
              return (
                <div
                  key={cap.title}
                  className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 shadow-xs flex flex-col justify-between gap-3"
                >
                  <div>
                    <div className="mb-3 flex items-center justify-between">
                      <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-blue-50 dark:bg-blue-950/60 text-blue-600 dark:text-blue-400">
                        <Icon className="h-4.5 w-4.5" aria-hidden="true" />
                      </div>
                      <span
                        className={`rounded-full px-2.5 py-0.5 text-[11px] font-semibold ${
                          cap.enabled
                            ? 'bg-emerald-50 dark:bg-emerald-950/50 text-emerald-700 dark:text-emerald-300'
                            : 'bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300'
                        }`}
                      >
                        {cap.badge}
                      </span>
                    </div>
                    <h3 className="text-sm font-semibold">{cap.title}</h3>
                    <p className="mt-1.5 text-xs text-[var(--text-secondary)] leading-relaxed">{cap.desc}</p>
                  </div>
                </div>
              );
            })}
          </div>
        </section>
      </main>
    </div>
  );
}
