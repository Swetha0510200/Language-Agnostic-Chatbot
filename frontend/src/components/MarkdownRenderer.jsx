import { useState } from 'react';
import { Check, Copy } from 'lucide-react';

function CodeBlock({ language, code }) {
  const [copied, setCopied] = useState(false);

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(code);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    } catch {}
  };

  return (
    <div className="my-3 overflow-hidden rounded-xl border border-slate-700 bg-slate-950 text-slate-100">
      <div className="flex items-center justify-between bg-slate-900 px-3.5 py-1.5 text-[11px] text-slate-300 border-b border-slate-800">
        <span className="font-mono font-semibold uppercase tracking-wide">{language || 'code'}</span>
        <button
          type="button"
          onClick={handleCopy}
          className="inline-flex items-center gap-1 rounded-md px-2 py-0.5 hover:bg-slate-800 transition"
        >
          {copied ? <Check className="h-3 w-3 text-emerald-400" /> : <Copy className="h-3 w-3" />}
          <span>{copied ? 'Copied' : 'Copy code'}</span>
        </button>
      </div>
      <pre className="overflow-x-auto p-3.5 text-xs font-mono leading-relaxed">
        <code>{code}</code>
      </pre>
    </div>
  );
}

function renderInline(text, keyPrefix) {
  // Split inline code, bold, italic, and markdown links safely
  const pattern = /(`[^`]+`|\*\*[^*]+\*\*|\[[^\]]+\]\(https?:\/\/[^)]+\))/g;
  const parts = text.split(pattern);
  return parts.map((part, idx) => {
    const key = `${keyPrefix}-${idx}`;
    if (part.startsWith('`') && part.endsWith('`') && part.length >= 2) {
      return (
        <code
          key={key}
          className="rounded bg-slate-200/80 dark:bg-slate-800 px-1.5 py-0.5 font-mono text-[12px] text-blue-700 dark:text-blue-300"
        >
          {part.slice(1, -1)}
        </code>
      );
    }
    if (part.startsWith('**') && part.endsWith('**') && part.length >= 4) {
      return <strong key={key} className="font-semibold">{part.slice(2, -2)}</strong>;
    }
    const linkMatch = part.match(/^\[([^\]]+)\]\((https?:\/\/[^)]+)\)$/);
    if (linkMatch) {
      return (
        <a
          key={key}
          href={linkMatch[2]}
          target="_blank"
          rel="noreferrer"
          className="font-medium text-blue-600 dark:text-blue-400 underline hover:opacity-80"
        >
          {linkMatch[1]}
        </a>
      );
    }
    return <span key={key}>{part}</span>;
  });
}

function renderTextBlock(block, blockIdx) {
  const lines = block.split(/\r?\n/);
  const elements = [];
  let listItems = [];
  let listOrdered = false;

  const flushList = (keySuffix) => {
    if (listItems.length === 0) return;
    const Tag = listOrdered ? 'ol' : 'ul';
    elements.push(
      <Tag
        key={`list-${blockIdx}-${keySuffix}`}
        className={`my-2 space-y-1.5 pl-5 text-sm leading-relaxed ${
          listOrdered ? 'list-decimal' : 'list-disc'
        }`}
      >
        {listItems.map((item, i) => (
          <li key={i}>{renderInline(item, `li-${blockIdx}-${keySuffix}-${i}`)}</li>
        ))}
      </Tag>
    );
    listItems = [];
  };

  lines.forEach((rawLine, lineIdx) => {
    const line = rawLine.trimEnd();
    const trimmed = line.trim();

    if (!trimmed) {
      flushList(lineIdx);
      return;
    }

    const headingMatch = trimmed.match(/^(#{1,3})\s+(.+)$/);
    if (headingMatch) {
      flushList(lineIdx);
      const level = headingMatch[1].length;
      const cls =
        level === 1
          ? 'mt-3 mb-1.5 text-base font-bold'
          : level === 2
            ? 'mt-3 mb-1 text-sm font-bold'
            : 'mt-2.5 mb-1 text-sm font-semibold text-blue-700 dark:text-blue-300';
      elements.push(
        <p key={`h-${blockIdx}-${lineIdx}`} className={cls}>
          {renderInline(headingMatch[2], `h-${blockIdx}-${lineIdx}`)}
        </p>
      );
      return;
    }

    const bulletMatch = trimmed.match(/^[-*•]\s+(.+)$/);
    if (bulletMatch) {
      if (listItems.length > 0 && listOrdered) flushList(lineIdx);
      listOrdered = false;
      listItems.push(bulletMatch[1]);
      return;
    }

    const orderedMatch = trimmed.match(/^\d+\.\s+(.+)$/);
    if (orderedMatch) {
      if (listItems.length > 0 && !listOrdered) flushList(lineIdx);
      listOrdered = true;
      listItems.push(orderedMatch[1]);
      return;
    }

    flushList(lineIdx);
    elements.push(
      <p key={`p-${blockIdx}-${lineIdx}`} className="my-1.5 text-sm leading-relaxed">
        {renderInline(trimmed, `p-${blockIdx}-${lineIdx}`)}
      </p>
    );
  });

  flushList('end');
  return elements;
}

export default function MarkdownRenderer({ content }) {
  if (!content) return null;

  // Split by fenced code blocks ```lang\n...\n```
  const segments = [];
  const regex = /```([a-zA-Z0-9_-]*)\r?\n([\s\S]*?)```/g;
  let lastIndex = 0;
  let match;

  while ((match = regex.exec(content)) !== null) {
    if (match.index > lastIndex) {
      segments.push({ type: 'text', value: content.slice(lastIndex, match.index) });
    }
    segments.push({ type: 'code', language: match[1], value: match[2].trimEnd() });
    lastIndex = regex.lastIndex;
  }
  if (lastIndex < content.length) {
    segments.push({ type: 'text', value: content.slice(lastIndex) });
  }

  return (
    <div className="space-y-1 break-words">
      {segments.map((seg, idx) =>
        seg.type === 'code' ? (
          <CodeBlock key={`code-${idx}`} language={seg.language} code={seg.value} />
        ) : (
          <div key={`txt-${idx}`}>{renderTextBlock(seg.value, idx)}</div>
        )
      )}
    </div>
  );
}
