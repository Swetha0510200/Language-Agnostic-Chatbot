import { useState } from 'react';
import { BookOpen, ChevronDown, ChevronUp, ExternalLink, FileText } from 'lucide-react';

export default function SourceCitations({ sources = [] }) {
  const [expanded, setExpanded] = useState(false);

  if (!sources || sources.length === 0) {
    return null;
  }

  return (
    <div className="mt-3 rounded-xl border border-slate-200 dark:border-slate-700/80 bg-slate-50/80 dark:bg-slate-900/60 p-3">
      <button
        type="button"
        onClick={() => setExpanded((prev) => !prev)}
        aria-expanded={expanded}
        className="flex w-full items-center justify-between text-left text-xs font-semibold text-slate-700 dark:text-slate-200"
      >
        <span className="inline-flex items-center gap-1.5">
          <BookOpen className="h-3.5 w-3.5 text-blue-600 dark:text-blue-400" />
          {sources[0]?.sourceType === 'EXTERNAL_API' ? 'External Public Source References' : 'Verified Source References'} ({sources.length})
        </span>
        {expanded ? <ChevronUp className="h-4 w-4" /> : <ChevronDown className="h-4 w-4" />}
      </button>

      {!expanded && (
        <div className="mt-2 flex flex-wrap gap-1.5">
          {sources.map((src, idx) => (
            <span
              key={`${src.documentId}-${idx}`}
              className="inline-flex items-center gap-1 rounded-md bg-white dark:bg-slate-800 border border-slate-200 dark:border-slate-700 px-2 py-0.5 text-[11px] text-slate-700 dark:text-slate-300"
            >
              <FileText className="h-3 w-3 text-blue-500 shrink-0" />
              <span className="truncate max-w-[180px]">{src.documentTitle}</span>
              {src.sourceType !== 'EXTERNAL_API' && (
                <span className="text-slate-400">p.{src.pageNumber}</span>
              )}
            </span>
          ))}
        </div>
      )}

      {expanded && (
        <div className="mt-3 space-y-2.5">
          {sources.map((src, idx) => (
            <div
              key={`${src.documentId}-${idx}`}
              className="rounded-lg border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800/80 p-2.5 text-xs"
            >
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="font-semibold text-slate-900 dark:text-slate-100">
                  {src.documentTitle}{' '}
                  <span className="font-normal text-slate-500 dark:text-slate-400">
                    ({src.fileName}{src.sourceType !== 'EXTERNAL_API' ? ` • Page ${src.pageNumber}` : ''})
                  </span>
                </div>
                <span className="rounded-full bg-blue-50 dark:bg-blue-950/60 px-2 py-0.5 text-[11px] font-medium text-blue-700 dark:text-blue-300">
                  {Math.round((src.relevanceScore || 0) * 100)}% match
                </span>
              </div>
              {src.sourceOrganization && (
                <p className="mt-0.5 text-[11px] text-slate-500 dark:text-slate-400">
                  Source Org: {src.sourceOrganization}
                </p>
              )}
              <p className="mt-1.5 text-slate-600 dark:text-slate-300 leading-relaxed">
                “{src.excerpt}”
              </p>
              {src.sourceUrl && (
                <a
                  href={src.sourceUrl}
                  target="_blank"
                  rel="noreferrer"
                  className="mt-1.5 inline-flex items-center gap-1 text-[11px] font-medium text-blue-600 dark:text-blue-400 hover:underline"
                >
                  Official Source Link <ExternalLink className="h-3 w-3" />
                </a>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
