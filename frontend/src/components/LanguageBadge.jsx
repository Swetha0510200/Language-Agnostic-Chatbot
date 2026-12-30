export const LANGUAGE_LABELS = {
  en: { name: 'English', native: 'English', bcp47: 'en-IN' },
  ta: { name: 'Tamil', native: 'தமிழ்', bcp47: 'ta-IN' },
  hi: { name: 'Hindi', native: 'हिन्दी', bcp47: 'hi-IN' },
  te: { name: 'Telugu', native: 'తెలుగు', bcp47: 'te-IN' },
  ml: { name: 'Malayalam', native: 'മലയാളം', bcp47: 'ml-IN' },
};

export function getLanguageLabel(code, languages = []) {
  const normalized = (code || 'en').toLowerCase();
  const fallback = LANGUAGE_LABELS[normalized];
  const fromApi = languages.find((l) => l.code.toLowerCase() === normalized);
  if (fromApi) {
    const cleanNative = fromApi.nativeName && !fromApi.nativeName.includes('?')
      ? fromApi.nativeName
      : fallback?.native || fromApi.name;
    return `${fromApi.name} (${cleanNative})`;
  }
  return fallback ? `${fallback.name} (${fallback.native})` : normalized.toUpperCase();
}

export function getBcp47Tag(code, languages = []) {
  const normalized = (code || 'en').toLowerCase();
  const fromApi = languages.find((l) => l.code.toLowerCase() === normalized);
  if (fromApi?.bcp47Tag) return fromApi.bcp47Tag;
  return LANGUAGE_LABELS[normalized]?.bcp47 || 'en-IN';
}

export default function LanguageBadge({ code, codeMixed = false, method = null }) {
  const info = LANGUAGE_LABELS[(code || 'en').toLowerCase()] || { name: code?.toUpperCase(), native: '' };
  return (
    <span className="inline-flex items-center gap-1.5 rounded-full border border-slate-200 dark:border-slate-700 bg-slate-100 dark:bg-slate-800 px-2.5 py-0.5 text-xs font-medium text-slate-700 dark:text-slate-200">
      <span>{info.name}</span>
      {codeMixed && (
        <span className="rounded bg-amber-100 dark:bg-amber-900/50 px-1.5 py-0.2 text-[10px] font-semibold text-amber-800 dark:text-amber-300">
          Code-Mixed
        </span>
      )}
      {method === 'manual_override' && (
        <span className="text-[10px] text-blue-600 dark:text-blue-400">(Manual)</span>
      )}
    </span>
  );
}
