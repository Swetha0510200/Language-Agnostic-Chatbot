import { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import {
  AlertTriangle,
  Bot,
  Check,
  CheckCircle2,
  Copy,
  Download,
  FileText,
  Flag,
  Globe,
  HelpCircle,
  LifeBuoy,
  MessageCircle,
  Mic,
  MicOff,
  Paperclip,
  Pencil,
  Plus,
  RotateCcw,
  Search,
  Send,
  ShieldAlert,
  ShieldCheck,
  Sparkles,
  StopCircle,
  ThumbsDown,
  ThumbsUp,
  Trash2,
  WifiOff,
  X,
} from 'lucide-react';
import api from '../api/client';
import AppShell from '../components/AppShell';
import LanguageBadge, { getBcp47Tag, getLanguageLabel } from '../components/LanguageBadge';
import MarkdownRenderer from '../components/MarkdownRenderer';
import SourceCitations from '../components/SourceCitations';
import VoicePlaybackControls from '../components/VoicePlaybackControls';
import { useAuth } from '../context/AuthContext';

export default function ChatPage() {
  const { conversationId } = useParams();
  const navigate = useNavigate();
  const { user } = useAuth();

  const [languages, setLanguages] = useState([]);
  const [systemStatus, setSystemStatus] = useState(null);
  const [conversations, setConversations] = useState([]);
  const [searchQuery, setSearchQuery] = useState('');
  const [activeConv, setActiveConv] = useState(null);
  const [messages, setMessages] = useState([]);

  const [preferredLanguage, setPreferredLanguage] = useState(user?.preferredLanguageCode || 'en');
  const [secondaryLanguage, setSecondaryLanguage] = useState(user?.secondaryLanguageCode || '');
  const [manualSourceLanguage, setManualSourceLanguage] = useState('auto');
  const [simplifyOutput, setSimplifyOutput] = useState(false);

  const [inputText, setInputText] = useState('');
  const [inputMode, setInputMode] = useState('TEXT');
  const [listening, setListening] = useState(false);
  const [voiceNotice, setVoiceNotice] = useState('');
  const [sending, setSending] = useState(false);
  const [streamStage, setStreamStage] = useState('');
  const [errorMsg, setErrorMsg] = useState('');
  const [isOnline, setIsOnline] = useState(typeof navigator !== 'undefined' ? navigator.onLine : true);

  // Feedback / Report / Support modal states
  const [feedbackMap, setFeedbackMap] = useState({});
  const [reportTarget, setReportTarget] = useState(null);
  const [reportComment, setReportComment] = useState('');
  const [supportTarget, setSupportTarget] = useState(null);
  const [supportSubject, setSupportSubject] = useState('');
  const [supportDesc, setSupportDesc] = useState('');
  const [toastMsg, setToastMsg] = useState('');
  const [copiedMsgId, setCopiedMsgId] = useState(null);
  const [editingConvId, setEditingConvId] = useState(null);
  const [editingTitle, setEditingTitle] = useState('');
  const [useContextMemory, setUseContextMemory] = useState(user?.contextMemoryEnabled !== false);
  const [attachment, setAttachment] = useState(null);
  const [uploadingFile, setUploadingFile] = useState(false);
  const [imageAnalysisNotice, setImageAnalysisNotice] = useState(null);

  const recognitionRef = useRef(null);
  const bottomRef = useRef(null);
  const abortControllerRef = useRef(null);
  const sendingRef = useRef(false);
  const fileInputRef = useRef(null);

  useEffect(() => {
    const onOnline = () => setIsOnline(true);
    const onOffline = () => setIsOnline(false);
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);
    return () => {
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
    };
  }, []);

  useEffect(() => {
    api.get('/languages/public').then((res) => setLanguages(res.data)).catch(() => {});
    api.get('/system/status').then((res) => setSystemStatus(res.data)).catch(() => {});
  }, []);

  const loadConversations = useCallback(async (q = '') => {
    try {
      const { data } = await api.get('/chat/conversations', { params: q ? { q } : {} });
      setConversations(data);
    } catch {}
  }, []);

  useEffect(() => {
    const timer = setTimeout(() => {
      loadConversations(searchQuery);
    }, 200);
    return () => clearTimeout(timer);
  }, [searchQuery, loadConversations]);

  const loadConversationDetail = useCallback(async (id) => {
    if (!id) {
      setActiveConv(null);
      setMessages([]);
      return;
    }
    try {
      const { data } = await api.get(`/chat/conversations/${id}`);
      setActiveConv(data);
      setMessages(data.messages || []);
      if (data.preferredLanguage) setPreferredLanguage(data.preferredLanguage);
      setSecondaryLanguage(data.secondaryLanguage || '');
    } catch (err) {
      setErrorMsg(err.friendlyMessage || 'Could not load conversation.');
    }
  }, []);

  useEffect(() => {
    loadConversationDetail(conversationId);
  }, [conversationId, loadConversationDetail]);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages, sending]);

  const showToast = (msg) => {
    setToastMsg(msg);
    setTimeout(() => setToastMsg(''), 3500);
  };

  const handleNewChat = () => {
    setActiveConv(null);
    setMessages([]);
    setErrorMsg('');
    navigate('/chat');
  };

  const handleDeleteConversation = async (id, e) => {
    e.stopPropagation();
    try {
      await api.delete(`/chat/conversations/${id}`);
      setConversations((prev) => prev.filter((c) => c.id !== id));
      if (String(id) === String(conversationId)) {
        handleNewChat();
      }
      showToast('Conversation deleted.');
    } catch (err) {
      setErrorMsg(err.friendlyMessage || 'Failed to delete conversation.');
    }
  };

  const handleExportConversation = async (id) => {
    try {
      const res = await api.get(`/chat/conversations/${id}/export`, { responseType: 'blob' });
      const url = window.URL.createObjectURL(new Blob([res.data]));
      const a = document.createElement('a');
      a.href = url;
      a.download = `conversation-${id}.md`;
      a.click();
      window.URL.revokeObjectURL(url);
    } catch (err) {
      setErrorMsg(err.friendlyMessage || 'Failed to export conversation.');
    }
  };

  const toggleVoiceInput = () => {
    setVoiceNotice('');
    if (listening && recognitionRef.current) {
      recognitionRef.current.stop();
      setListening(false);
      return;
    }

    const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!SpeechRecognition) {
      setVoiceNotice('Voice input via Web Speech API is not supported in this browser. Try Chrome or Edge, or type your question.');
      return;
    }

    try {
      const recognition = new SpeechRecognition();
      const langTag =
        manualSourceLanguage !== 'auto'
          ? getBcp47Tag(manualSourceLanguage, languages)
          : getBcp47Tag(preferredLanguage, languages);
      recognition.lang = langTag;
      recognition.interimResults = true;
      recognition.continuous = false;

      recognition.onstart = () => setListening(true);
      recognition.onresult = (event) => {
        let transcript = '';
        for (let i = 0; i < event.results.length; i++) {
          transcript += event.results[i][0].transcript;
        }
        setInputText(transcript);
        setInputMode('VOICE');
      };
      recognition.onerror = (event) => {
        setListening(false);
        setVoiceNotice(`Microphone notice: ${event.error}. You can edit or type your message manually.`);
      };
      recognition.onend = () => setListening(false);

      recognitionRef.current = recognition;
      recognition.start();
    } catch (err) {
      setListening(false);
      setVoiceNotice('Could not start microphone: ' + err.message);
    }
  };

  const handleStartRename = (conv, e) => {
    e.stopPropagation();
    setEditingConvId(conv.id);
    setEditingTitle(conv.title || '');
  };

  const handleSaveRename = async (convId, e) => {
    if (e) e.stopPropagation();
    const clean = editingTitle.trim();
    if (!clean) {
      setEditingConvId(null);
      return;
    }
    try {
      const { data } = await api.put(`/chat/conversations/${convId}`, { title: clean });
      setConversations((prev) => prev.map((c) => (c.id === convId ? { ...c, title: data.title } : c)));
      if (activeConv?.id === convId) {
        setActiveConv((prev) => (prev ? { ...prev, title: data.title } : prev));
      }
      setEditingConvId(null);
      showToast('Conversation renamed.');
    } catch (err) {
      setErrorMsg(err.friendlyMessage || 'Could not rename conversation.');
    }
  };

  const handleAttachmentSelect = async (e) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;

    setErrorMsg('');
    setImageAnalysisNotice(null);
    setUploadingFile(true);

    try {
      const isImage = /\.(png|jpe?g|webp)$/i.test(file.name) || file.type?.startsWith('image/');
      if (isImage) {
        const fd = new FormData();
        fd.append('image', file);
        fd.append('prompt', inputText.trim() || 'Describe this image clearly and extract any visible text.');
        fd.append('preferredLanguage', preferredLanguage);
        const { data } = await api.post('/chat/analyze-image', fd, {
          headers: { 'Content-Type': 'multipart/form-data' },
        });
        setImageAnalysisNotice({
          fileName: file.name,
          supported: Boolean(data.supported),
          modelUsed: data.modelUsed,
          content: data.content,
        });
      } else {
        const fd = new FormData();
        fd.append('file', file);
        const { data } = await api.post('/chat/extract-attachment', fd, {
          headers: { 'Content-Type': 'multipart/form-data' },
        });
        setAttachment({
          fileName: data.fileName,
          fileType: data.fileType,
          pageCount: data.pageCount,
          extractedText: data.extractedText,
        });
        if (!inputText.trim()) {
          setInputText(`Summarize '${data.fileName}' and list its key points.`);
        }
        showToast(`Attached ${data.fileName} (${data.pageCount} page${data.pageCount > 1 ? 's' : ''}) for Q&A.`);
      }
    } catch (err) {
      setErrorMsg(err.friendlyMessage || 'Could not process the selected file.');
    } finally {
      setUploadingFile(false);
    }
  };

  const handleCopyMessage = async (msgId, text) => {
    try {
      await navigator.clipboard.writeText(text || '');
      setCopiedMsgId(msgId);
      setTimeout(() => setCopiedMsgId((prev) => (prev === msgId ? null : prev)), 2000);
    } catch {
      setToastMsg('Copy failed. Please copy text manually.');
    }
  };

  const handleStopGeneration = () => {
    if (abortControllerRef.current) {
      abortControllerRef.current.abort();
      abortControllerRef.current = null;
    }
  };

  const handleSend = async (e) => {
    if (e) e.preventDefault();
    const trimmed = inputText.trim();
    if (!trimmed || sendingRef.current) return;
    await sendPrompt(trimmed, attachment);
  };

  const handleRegenerate = async (assistantIndex) => {
    if (sendingRef.current) return;
    let promptText = '';
    for (let i = assistantIndex - 1; i >= 0; i--) {
      if (messages[i]?.senderType === 'USER') {
        promptText = (messages[i].originalText || '').replace(/^\[Attached:[^\]]+\]\n?/, '').trim();
        break;
      }
    }
    if (!promptText) return;
    await sendPrompt(promptText, null);
  };

  const sendPrompt = async (trimmed, currentAttachment) => {
    if (!trimmed || sendingRef.current) return;

    sendingRef.current = true;
    setErrorMsg('');
    setSending(true);
    setStreamStage('Understanding question...');
    const controller = new AbortController();
    abortControllerRef.current = controller;

    const tempUserId = `temp-user-${Date.now()}`;
    const tempAiId = `temp-ai-${Date.now()}`;
    const optimisticUserMsg = {
      id: tempUserId,
      senderType: 'USER',
      originalText: currentAttachment ? `[Attached: ${currentAttachment.fileName}]\n${trimmed}` : trimmed,
      detectedLanguage: manualSourceLanguage === 'auto' ? preferredLanguage : manualSourceLanguage,
      inputMode,
      createdAt: new Date().toISOString(),
    };
    const optimisticAiMsg = {
      id: tempAiId,
      senderType: 'ASSISTANT',
      originalText: '',
      responseText: '',
      responseLanguage: preferredLanguage,
      detectedLanguage: manualSourceLanguage === 'auto' ? preferredLanguage : manualSourceLanguage,
      verificationStatus: 'GENERAL_AI',
      isStreaming: true,
      sources: [],
      createdAt: new Date().toISOString(),
    };

    setMessages((prev) => [...prev, optimisticUserMsg, optimisticAiMsg]);
    setInputText('');
    setAttachment(null);

    let streamedAnyToken = false;
    let completedMessage = null;

    try {
      const apiBase = import.meta.env.VITE_API_BASE_URL || '/api';
      const token = localStorage.getItem('lac_token');
      const res = await fetch(`${apiBase}/chat/ask/stream`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Accept: 'text/event-stream',
          ...(token ? { Authorization: `Bearer ${token}` } : {}),
        },
        body: JSON.stringify({
          conversationId: activeConv?.id || (conversationId ? Number(conversationId) : null),
          message: trimmed,
          preferredLanguage,
          secondaryLanguage: secondaryLanguage || null,
          manualSourceLanguage: manualSourceLanguage === 'auto' ? null : manualSourceLanguage,
          simplifyOutput,
          inputMode,
          attachmentName: currentAttachment?.fileName || null,
          attachmentText: currentAttachment?.extractedText || null,
          useContextMemory,
        }),
        signal: controller.signal,
      });

      if (res.status === 401) {
        localStorage.removeItem('lac_token');
        localStorage.removeItem('lac_user');
        window.location.href = '/login';
        return;
      }
      if (!res.ok || !res.body) {
        let errText = `Request failed (${res.status})`;
        try {
          const errJson = await res.json();
          if (errJson?.message) errText = errJson.message;
        } catch {
          // ignore non-json error
        }
        throw new Error(errText);
      }

      const reader = res.body.getReader();
      const decoder = new TextDecoder('utf-8');
      let buffer = '';

      const processFrame = (rawFrame) => {
        const lines = rawFrame.split(/\r?\n/);
        let eventName = 'message';
        const dataLines = [];
        for (const line of lines) {
          if (line.startsWith('event:')) {
            eventName = line.slice(6).trim();
          } else if (line.startsWith('data:')) {
            dataLines.push(line.slice(5).trimStart());
          }
        }
        if (dataLines.length === 0) return;
        const payloadStr = dataLines.join('\n');
        let payload;
        try {
          payload = JSON.parse(payloadStr);
        } catch {
          return;
        }

        if (eventName === 'stage') {
          if (payload.label) setStreamStage(payload.label);
        } else if (eventName === 'delta') {
          const tok = payload.token || '';
          if (tok) {
            streamedAnyToken = true;
            setMessages((prev) =>
              prev.map((m) =>
                m.id === tempAiId
                  ? { ...m, responseText: (m.responseText || '') + tok, originalText: (m.originalText || '') + tok }
                  : m
              )
            );
          }
        } else if (eventName === 'complete') {
          completedMessage = payload;
        } else if (eventName === 'error') {
          throw new Error(payload.message || 'Unable to generate response.');
        }
      };

      while (true) {
        const { done, value } = await reader.read();
        if (done) break;
        buffer += decoder.decode(value, { stream: true });
        const parts = buffer.split(/\r?\n\r?\n/);
        buffer = parts.pop() || '';
        for (const part of parts) {
          if (part.trim()) processFrame(part);
        }
      }
      if (buffer.trim()) {
        processFrame(buffer);
      }

      setInputMode('TEXT');
      await loadConversations(searchQuery);
      if (completedMessage?.conversationId) {
        if (!conversationId || Number(conversationId) !== completedMessage.conversationId) {
          navigate(`/chat/${completedMessage.conversationId}`, { replace: true });
        } else {
          await loadConversationDetail(completedMessage.conversationId);
        }
      } else {
        setMessages((prev) => prev.filter((m) => m.id !== tempAiId));
      }
    } catch (err) {
      if (err.name === 'AbortError' || err.name === 'CanceledError' || err.code === 'ERR_CANCELED') {
        setMessages((prev) =>
          streamedAnyToken
            ? prev.map((m) =>
                m.id === tempAiId
                  ? {
                      ...m,
                      isStreaming: false,
                      uncertaintyWarning: 'Generation stopped before completion.',
                    }
                  : m
              )
            : prev.filter((m) => m.id !== tempUserId && m.id !== tempAiId)
        );
        if (!streamedAnyToken) {
          setInputText(trimmed);
          if (currentAttachment) setAttachment(currentAttachment);
        }
        setToastMsg('Generation stopped.');
      } else {
        setMessages((prev) => prev.filter((m) => m.id !== tempUserId && m.id !== tempAiId));
        setInputText(trimmed);
        if (currentAttachment) setAttachment(currentAttachment);
        setErrorMsg(err.friendlyMessage || err.message || 'Unable to process your question right now.');
      }
    } finally {
      abortControllerRef.current = null;
      sendingRef.current = false;
      setSending(false);
      setStreamStage('');
    }
  };

  const handleFeedback = async (messageId, rating, reportedIncorrect = false, comment = '') => {
    try {
      await api.post('/feedback', {
        messageId,
        rating,
        reportedIncorrect,
        comment: comment || null,
      });
      setFeedbackMap((prev) => ({ ...prev, [messageId]: { rating, reportedIncorrect } }));
      showToast(reportedIncorrect ? 'Issue reported to administrators.' : 'Thank you for your feedback!');
      setReportTarget(null);
      setReportComment('');
    } catch (err) {
      setErrorMsg(err.friendlyMessage || 'Could not submit feedback.');
    }
  };

  const handleCreateSupportTicket = async (e) => {
    e.preventDefault();
    if (!supportSubject.trim() || !supportDesc.trim()) return;
    try {
      await api.post('/support', {
        conversationId: activeConv?.id || null,
        messageId: supportTarget?.id || null,
        subject: supportSubject.trim(),
        description: supportDesc.trim(),
        preferredLanguage,
      });
      setSupportTarget(null);
      setSupportSubject('');
      setSupportDesc('');
      showToast('Support escalation ticket created.');
    } catch (err) {
      setErrorMsg(err.friendlyMessage || 'Could not create support request.');
    }
  };

  const sidebarExtra = (
    <div className="flex flex-col flex-1 min-h-0 p-3 gap-2.5">
      <button
        type="button"
        onClick={handleNewChat}
        className="flex w-full items-center justify-center gap-2 rounded-xl bg-blue-600 px-3 py-2 text-xs font-semibold text-white hover:bg-blue-700 transition"
      >
        <Plus className="h-4 w-4" />
        <span>New Conversation</span>
      </button>

      <search>
        <div className="relative">
          <Search className="absolute left-2.5 top-1/2 -translate-y-1/2 h-3.5 w-3.5 text-slate-400" />
          <input
            type="search"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder="Search history..."
            aria-label="Search conversations"
            className="w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-page)] pl-8 pr-2.5 py-1.5 text-xs"
          />
        </div>
      </search>

      <div className="scroll-region flex-1 space-y-1 pr-1">
        {conversations.length === 0 ? (
          <p className="px-2 py-4 text-center text-xs text-[var(--text-secondary)]">
            No conversations yet. Start asking below!
          </p>
        ) : (
          conversations.map((conv) => {
            const isSelected = String(conv.id) === String(conversationId);
            const isEditing = editingConvId === conv.id;
            return (
              <div
                key={conv.id}
                onClick={() => !isEditing && navigate(`/chat/${conv.id}`)}
                className={`group flex items-center justify-between gap-1.5 rounded-xl px-2.5 py-2 text-xs cursor-pointer transition ${
                  isSelected
                    ? 'bg-blue-50 dark:bg-blue-950/60 text-blue-700 dark:text-blue-300 font-semibold'
                    : 'text-[var(--text-secondary)] hover:bg-[var(--bg-elevated)] hover:text-[var(--text-primary)]'
                }`}
              >
                {isEditing ? (
                  <div className="flex items-center gap-1 flex-1 min-w-0" onClick={(e) => e.stopPropagation()}>
                    <input
                      type="text"
                      value={editingTitle}
                      onChange={(e) => setEditingTitle(e.target.value)}
                      onKeyDown={(e) => {
                        if (e.key === 'Enter') handleSaveRename(conv.id, e);
                        if (e.key === 'Escape') setEditingConvId(null);
                      }}
                      autoFocus
                      aria-label="Rename conversation title"
                      className="min-w-0 flex-1 rounded border border-blue-400 bg-[var(--bg-page)] px-1.5 py-0.5 text-xs text-[var(--text-primary)]"
                    />
                    <button
                      type="button"
                      onClick={(e) => handleSaveRename(conv.id, e)}
                      className="rounded p-1 text-emerald-600 hover:bg-emerald-50 dark:hover:bg-emerald-950/40"
                      aria-label="Save title"
                    >
                      <Check className="h-3.5 w-3.5" aria-hidden="true" />
                    </button>
                  </div>
                ) : (
                  <>
                    <span className="truncate flex-1">{conv.title}</span>
                    <div className="flex items-center gap-0.5 opacity-0 group-hover:opacity-100 transition">
                      <button
                        type="button"
                        onClick={(e) => handleStartRename(conv, e)}
                        className="rounded p-1 text-slate-400 hover:text-blue-600 transition"
                        title="Rename conversation"
                        aria-label="Rename conversation"
                      >
                        <Pencil className="h-3 w-3" aria-hidden="true" />
                      </button>
                      <button
                        type="button"
                        onClick={(e) => handleDeleteConversation(conv.id, e)}
                        className="rounded p-1 text-slate-400 hover:text-red-500 transition"
                        title="Delete conversation"
                        aria-label="Delete conversation"
                      >
                        <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                      </button>
                    </div>
                  </>
                )}
              </div>
            );
          })
        )}
      </div>
    </div>
  );

  return (
    <AppShell sidebarExtra={sidebarExtra}>
      {/* Top Controls Bar */}
      <div className="border-b border-[var(--border-subtle)] bg-[var(--bg-surface)] px-4 py-2.5 flex flex-wrap items-center justify-between gap-3">
        <div className="min-w-0 flex items-center gap-2">
          <h1 className="truncate text-sm sm:text-base font-bold">
            {activeConv?.title || 'New Multilingual Assistant Session'}
          </h1>
          {systemStatus && (
            <span
              title={systemStatus.message}
              className={`hidden md:inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-[11px] font-medium ${
                systemStatus.llmConfigured || systemStatus.bhashiniConfigured
                  ? 'bg-emerald-50 dark:bg-emerald-950/50 text-emerald-700 dark:text-emerald-300'
                  : 'bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300'
              }`}
            >
              <ShieldCheck className="h-3 w-3" />
              {systemStatus.llmConfigured
                ? `AI: ${systemStatus.llmProvider}${systemStatus.llmModel ? ` (${systemStatus.llmModel})` : ''}${systemStatus.webSearchConfigured ? ' + Search' : ''}`
                : 'Verified Local RAG'}
            </span>
          )}
        </div>

        <div className="flex flex-wrap items-center gap-2 text-xs">
          <label className="inline-flex items-center gap-1.5">
            <span className="text-[var(--text-secondary)] hidden sm:inline">Answer in:</span>
            <select
              aria-label="Preferred response language"
              value={preferredLanguage}
              onChange={(e) => setPreferredLanguage(e.target.value)}
              className="rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-page)] px-2 py-1.5 text-xs font-medium"
            >
              {languages.map((l) => (
                <option key={l.code} value={l.code}>
                  {l.name} ({l.nativeName})
                </option>
              ))}
            </select>
          </label>

          <label className="inline-flex items-center gap-1.5">
            <span className="text-[var(--text-secondary)] hidden md:inline">Compare:</span>
            <select
              aria-label="Side-by-side comparison language"
              value={secondaryLanguage}
              onChange={(e) => setSecondaryLanguage(e.target.value)}
              className="rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-page)] px-2 py-1.5 text-xs"
            >
              <option value="">Single Language</option>
              {languages
                .filter((l) => l.code !== preferredLanguage)
                .map((l) => (
                  <option key={l.code} value={l.code}>
                    + {l.name}
                  </option>
                ))}
            </select>
          </label>

          <button
            type="button"
            onClick={() => setSimplifyOutput((s) => !s)}
            aria-pressed={simplifyOutput}
            className={`inline-flex items-center gap-1 rounded-lg border px-2.5 py-1.5 text-xs font-medium transition ${
              simplifyOutput
                ? 'border-blue-500 bg-blue-50 dark:bg-blue-950/60 text-blue-700 dark:text-blue-300'
                : 'border-[var(--border-subtle)] text-[var(--text-secondary)] hover:bg-[var(--bg-elevated)]'
            }`}
            title="Include plain-language simplified summary"
          >
            <Sparkles className="h-3.5 w-3.5" aria-hidden="true" />
            <span className="hidden sm:inline">Simple Mode</span>
          </button>

          <button
            type="button"
            onClick={() => setUseContextMemory((m) => !m)}
            aria-pressed={useContextMemory}
            className={`inline-flex items-center gap-1 rounded-lg border px-2.5 py-1.5 text-xs font-medium transition ${
              useContextMemory
                ? 'border-emerald-500/60 bg-emerald-50/70 dark:bg-emerald-950/40 text-emerald-700 dark:text-emerald-300'
                : 'border-[var(--border-subtle)] text-[var(--text-secondary)] hover:bg-[var(--bg-elevated)]'
            }`}
            title={useContextMemory ? 'Using conversation memory for follow-ups' : 'Stateless mode (history ignored)'}
          >
            <span className="hidden sm:inline">Memory: {useContextMemory ? 'On' : 'Off'}</span>
            <span className="sm:hidden">{useContextMemory ? 'Mem: On' : 'Mem: Off'}</span>
          </button>

          {activeConv?.id && (
            <button
              type="button"
              onClick={() => handleExportConversation(activeConv.id)}
              className="inline-flex items-center gap-1 rounded-lg border border-[var(--border-subtle)] px-2.5 py-1.5 text-xs font-medium hover:bg-[var(--bg-elevated)] transition"
              title="Export conversation as Markdown"
            >
              <Download className="h-3.5 w-3.5" />
              <span className="hidden sm:inline">Export</span>
            </button>
          )}
        </div>
      </div>

      {/* Offline / Error / Toast Banners */}
      {!isOnline && (
        <div className="flex items-center gap-2 bg-amber-50 dark:bg-amber-950/60 border-b border-amber-200 dark:border-amber-800 px-4 py-2 text-xs text-amber-800 dark:text-amber-200">
          <WifiOff className="h-4 w-4 shrink-0" />
          <span>Low or offline network detected. Messages require connectivity to the Spring Boot server.</span>
        </div>
      )}
      {errorMsg && (
        <div role="alert" className="flex items-center justify-between gap-2 bg-red-50 dark:bg-red-950/60 border-b border-red-200 dark:border-red-900 px-4 py-2 text-xs text-red-700 dark:text-red-300">
          <span>{errorMsg}</span>
          <button type="button" onClick={() => setErrorMsg('')} className="font-semibold underline">
            Dismiss
          </button>
        </div>
      )}
      {toastMsg && (
        <div role="status" className="bg-emerald-50 dark:bg-emerald-950/60 border-b border-emerald-200 dark:border-emerald-900 px-4 py-2 text-xs text-emerald-700 dark:text-emerald-300">
          {toastMsg}
        </div>
      )}

      {/* Messages Viewport */}
      <div className="scroll-region flex-1 px-4 py-6 sm:px-6">
        <div className="mx-auto max-w-4xl space-y-6">
          {messages.length === 0 ? (
            <div className="rounded-2xl border border-dashed border-[var(--border-subtle)] bg-[var(--bg-surface)] p-8 text-center space-y-4">
              <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl bg-blue-50 dark:bg-blue-950/60 text-blue-600 dark:text-blue-400">
                <Bot className="h-6 w-6" />
              </div>
              <div>
                <h2 className="text-lg font-bold">Intelligent Multilingual AI Assistant</h2>
                <p className="mt-1 max-w-xl mx-auto text-sm text-[var(--text-secondary)]">
                  Ask general knowledge, coding, math, current events, or verified scholarship questions in
                  English, தமிழ், हिन्दी, తెలుగు, മലയാളം, or code-mixed text (Tanglish/Hinglish).
                </p>
              </div>
              <div className="flex flex-wrap justify-center gap-2 pt-2">
                {[
                  'Hii, I am Swetha',
                  'Explain binary search in Python in 3 lines',
                  'Calculate 15% of 2400 step by step',
                  'Who can apply for the PM-USP Central Sector Scholarship?',
                  'கல்வி உதவித்தொகை தகுதி மற்றும் தொகை என்ன?',
                  'छात्रवृत्ति के लिए कौन आवेदन कर सकता है?',
                ].map((sample) => (
                  <button
                    key={sample}
                    type="button"
                    onClick={() => setInputText(sample)}
                    className="rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-page)] px-3 py-1.5 text-xs hover:border-blue-500 transition"
                  >
                    {sample}
                  </button>
                ))}
              </div>
            </div>
          ) : (
            messages.map((msg, msgIdx) => {
              const isUser = msg.senderType === 'USER';
              if (isUser) {
                return (
                  <div key={msg.id} className="flex justify-end">
                    <div className="max-w-2xl rounded-2xl rounded-br-sm bg-blue-600 px-4 py-3 text-sm text-white shadow-xs">
                      <p className="whitespace-pre-wrap leading-relaxed">{msg.originalText}</p>
                      <div className="mt-2 flex flex-wrap items-center gap-2 text-[11px] text-blue-100">
                        <span>{msg.inputMode === 'VOICE' ? 'Voice Input' : 'Text'}</span>
                        <span>• Detected: {getLanguageLabel(msg.detectedLanguage, languages)}</span>
                        {msg.codeMixed && <span className="rounded bg-blue-500 px-1.5 py-0.5">Code-Mixed</span>}
                      </div>
                    </div>
                  </div>
                );
              }

              const statusBadgeMap = {
                VERIFIED: { label: 'Verified Knowledge Base', cls: 'bg-emerald-50 dark:bg-emerald-950/60 text-emerald-700 dark:text-emerald-300 border-emerald-200 dark:border-emerald-800', Icon: CheckCircle2 },
                PARTIAL: { label: 'Partial Answer — Review Sources', cls: 'bg-amber-50 dark:bg-amber-950/60 text-amber-700 dark:text-amber-300 border-amber-200 dark:border-amber-800', Icon: AlertTriangle },
                HYBRID: { label: 'Hybrid: PDFs + Web', cls: 'bg-teal-50 dark:bg-teal-950/60 text-teal-700 dark:text-teal-300 border-teal-200 dark:border-teal-800', Icon: Globe },
                EXTERNAL_SOURCE: { label: 'Web Search / Live Source', cls: 'bg-indigo-50 dark:bg-indigo-950/60 text-indigo-700 dark:text-indigo-300 border-indigo-200 dark:border-indigo-800', Icon: Globe },
                GENERAL_AI: { label: 'AI Assistant', cls: 'bg-purple-50 dark:bg-purple-950/60 text-purple-700 dark:text-purple-300 border-purple-200 dark:border-purple-800', Icon: Sparkles },
                CONVERSATIONAL: { label: 'Greeting / Assistant', cls: 'bg-sky-50 dark:bg-sky-950/60 text-sky-700 dark:text-sky-300 border-sky-200 dark:border-sky-800', Icon: MessageCircle },
                UNVERIFIED: { label: 'Unavailable / Not Found', cls: 'bg-red-50 dark:bg-red-950/60 text-red-700 dark:text-red-300 border-red-200 dark:border-red-900', Icon: ShieldAlert },
              };
              const statusBadge = statusBadgeMap[msg.verificationStatus] || statusBadgeMap.UNVERIFIED;

              const StatusIcon = statusBadge.Icon;
              const fb = feedbackMap[msg.id];
              const isLastAssistant = !msg.isStreaming && msgIdx === messages.length - 1;

              return (
                <div key={msg.id} className="flex justify-start">
                  <div className="w-full max-w-3xl rounded-2xl rounded-bl-sm border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-4 sm:p-5 shadow-xs space-y-3">
                    {/* Meta Header */}
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div className="flex flex-wrap items-center gap-2">
                        <span className={`inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 text-xs font-semibold ${statusBadge.cls}`}>
                          <StatusIcon className="h-3.5 w-3.5" aria-hidden="true" />
                          <span>{statusBadge.label}</span>
                        </span>
                        <LanguageBadge
                          code={msg.detectedLanguage}
                          codeMixed={msg.codeMixed}
                          method={msg.detectionMethod}
                        />
                        {msg.confidenceScore != null && msg.verificationStatus !== 'CONVERSATIONAL' && !msg.isStreaming && (
                          <span className="text-xs text-[var(--text-secondary)]">
                            Confidence: <strong>{Math.round(msg.confidenceScore * 100)}%</strong>
                          </span>
                        )}
                        {msg.responseTimeMs != null && (
                          <span className="text-[11px] text-[var(--text-secondary)]">
                            • {msg.responseTimeMs} ms
                          </span>
                        )}
                      </div>
                      {!msg.isStreaming && (
                        <div className="flex items-center gap-1.5">
                          {isLastAssistant && !sending && (
                            <button
                              type="button"
                              onClick={() => handleRegenerate(msgIdx)}
                              className="inline-flex items-center gap-1 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-page)] px-2 py-1 text-[11px] font-medium hover:bg-[var(--bg-elevated)] transition"
                              title="Regenerate response"
                            >
                              <RotateCcw className="h-3 w-3" aria-hidden="true" />
                              <span className="hidden sm:inline">Regenerate</span>
                            </button>
                          )}
                          <button
                            type="button"
                            onClick={() => handleCopyMessage(msg.id, msg.responseText || msg.originalText)}
                            className="inline-flex items-center gap-1 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-page)] px-2 py-1 text-[11px] font-medium hover:bg-[var(--bg-elevated)] transition"
                            title="Copy full response"
                          >
                            {copiedMsgId === msg.id ? (
                              <>
                                <Check className="h-3 w-3 text-emerald-600" aria-hidden="true" />
                                <span>Copied</span>
                              </>
                            ) : (
                              <>
                                <Copy className="h-3 w-3" aria-hidden="true" />
                                <span className="hidden sm:inline">Copy</span>
                              </>
                            )}
                          </button>
                          <VoicePlaybackControls
                            text={msg.responseText || msg.originalText}
                            languageCode={msg.responseLanguage || preferredLanguage}
                            languages={languages}
                          />
                        </div>
                      )}
                    </div>

                    {/* Warnings */}
                    {msg.uncertaintyWarning && (
                      <div className="flex items-start gap-2 rounded-xl border border-amber-200 dark:border-amber-800 bg-amber-50 dark:bg-amber-950/40 p-3 text-xs text-amber-800 dark:text-amber-200">
                        <AlertTriangle className="h-4 w-4 shrink-0 mt-0.5" aria-hidden="true" />
                        <span>{msg.uncertaintyWarning}</span>
                      </div>
                    )}
                    {msg.contradictionWarning && (
                      <div className="flex items-start gap-2 rounded-xl border border-orange-200 dark:border-orange-800 bg-orange-50 dark:bg-orange-950/40 p-3 text-xs text-orange-800 dark:text-orange-200">
                        <ShieldAlert className="h-4 w-4 shrink-0 mt-0.5" aria-hidden="true" />
                        <span>{msg.contradictionWarning}</span>
                      </div>
                    )}

                    {/* Answer Body (Streaming Stage / Single / Side-by-Side) */}
                    {msg.isStreaming && !(msg.responseText || msg.originalText) ? (
                      <div className="flex items-center gap-2.5 text-sm text-[var(--text-secondary)] py-1">
                        <span className="h-4 w-4 animate-spin rounded-full border-2 border-blue-600 border-t-transparent" />
                        <span>{streamStage || 'Preparing response...'}</span>
                      </div>
                    ) : msg.secondaryResponseText ? (
                      <div className="grid gap-3 md:grid-cols-2">
                        <div className="rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-page)] p-3">
                          <p className="mb-1.5 text-[11px] font-bold uppercase tracking-wider text-blue-600 dark:text-blue-400">
                            {getLanguageLabel(msg.responseLanguage, languages)}
                          </p>
                          <MarkdownRenderer content={msg.responseText || msg.originalText} />
                        </div>
                        <div className="rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-page)] p-3">
                          <p className="mb-1.5 text-[11px] font-bold uppercase tracking-wider text-purple-600 dark:text-purple-400">
                            {getLanguageLabel(msg.secondaryResponseLanguage, languages)}
                          </p>
                          <MarkdownRenderer content={msg.secondaryResponseText} />
                        </div>
                      </div>
                    ) : (
                      <MarkdownRenderer content={msg.responseText || msg.originalText} />
                    )}

                    {/* Simplified Plain-Language View */}
                    {msg.simplifiedText && (
                      <div className="rounded-xl border border-blue-200 dark:border-blue-900 bg-blue-50/70 dark:bg-blue-950/30 p-3 text-xs space-y-1">
                        <p className="font-semibold text-blue-700 dark:text-blue-300 flex items-center gap-1">
                          <Sparkles className="h-3.5 w-3.5" aria-hidden="true" />
                          <span>Plain-Language Summary</span>
                        </p>
                        <MarkdownRenderer content={msg.simplifiedText} className="text-xs text-slate-700 dark:text-slate-200" />
                      </div>
                    )}

                    {/* Verified Source References */}
                    <SourceCitations sources={msg.sources} />

                    {/* Live streaming indicator OR Feedback & Human Escalation Bar */}
                    {msg.isStreaming ? (
                      <div className="flex items-center justify-between gap-2 border-t border-[var(--border-subtle)] pt-2.5 text-xs text-[var(--text-secondary)]">
                        <span className="inline-flex items-center gap-2">
                          <span className="h-2 w-2 rounded-full bg-blue-500 animate-pulse" />
                          <span>{streamStage || 'Streaming response...'}</span>
                        </span>
                        <button
                          type="button"
                          onClick={handleStopGeneration}
                          className="inline-flex items-center gap-1 rounded-lg border border-red-300 dark:border-red-800 px-2 py-0.5 text-xs font-semibold text-red-600 dark:text-red-400 hover:bg-red-50 dark:hover:bg-red-950/40"
                        >
                          <StopCircle className="h-3.5 w-3.5" aria-hidden="true" />
                          <span>Stop</span>
                        </button>
                      </div>
                    ) : (
                      <div className="flex flex-wrap items-center justify-between gap-2 border-t border-[var(--border-subtle)] pt-2.5 text-xs">
                        <div className="flex items-center gap-1.5">
                          <button
                            type="button"
                            onClick={() => handleFeedback(msg.id, 'HELPFUL', false)}
                            className={`inline-flex items-center gap-1 rounded-lg px-2 py-1 border transition ${
                              fb?.rating === 'HELPFUL'
                                ? 'border-emerald-500 bg-emerald-50 dark:bg-emerald-950/60 text-emerald-700 dark:text-emerald-300'
                                : 'border-[var(--border-subtle)] hover:bg-[var(--bg-elevated)]'
                            }`}
                          >
                            <ThumbsUp className="h-3.5 w-3.5" aria-hidden="true" />
                            <span>Helpful</span>
                          </button>
                          <button
                            type="button"
                            onClick={() => handleFeedback(msg.id, 'NOT_HELPFUL', false)}
                            className={`inline-flex items-center gap-1 rounded-lg px-2 py-1 border transition ${
                              fb?.rating === 'NOT_HELPFUL' && !fb?.reportedIncorrect
                                ? 'border-amber-500 bg-amber-50 dark:bg-amber-950/60 text-amber-700 dark:text-amber-300'
                                : 'border-[var(--border-subtle)] hover:bg-[var(--bg-elevated)]'
                            }`}
                          >
                            <ThumbsDown className="h-3.5 w-3.5" aria-hidden="true" />
                            <span>Not helpful</span>
                          </button>
                          <button
                            type="button"
                            onClick={() => setReportTarget(msg)}
                            className="inline-flex items-center gap-1 rounded-lg border border-[var(--border-subtle)] px-2 py-1 hover:bg-red-50 dark:hover:bg-red-950/40 hover:text-red-600 transition"
                          >
                            <Flag className="h-3.5 w-3.5" aria-hidden="true" />
                            <span>Report</span>
                          </button>
                        </div>

                        <button
                          type="button"
                          onClick={() => {
                            setSupportTarget(msg);
                            setSupportSubject('Clarification needed on verified response');
                            setSupportDesc(msg.responseText?.slice(0, 300) || '');
                          }}
                          className="inline-flex items-center gap-1 text-blue-600 dark:text-blue-400 hover:underline font-medium"
                        >
                          <LifeBuoy className="h-3.5 w-3.5" aria-hidden="true" />
                          <span>Escalate to Human Support</span>
                        </button>
                      </div>
                    )}
                  </div>
                </div>
              );
            })
          )}
          <div ref={bottomRef} />
        </div>
      </div>

      {/* Composer */}
      <div className="border-t border-[var(--border-subtle)] bg-[var(--bg-surface)] px-4 py-3 sm:px-6">
        <form onSubmit={handleSend} className="mx-auto max-w-4xl space-y-2">
          {voiceNotice && (
            <p className="text-xs text-amber-600 dark:text-amber-400">{voiceNotice}</p>
          )}
          {attachment && (
            <div className="flex items-center justify-between gap-2 rounded-xl border border-blue-200 dark:border-blue-900 bg-blue-50/70 dark:bg-blue-950/40 px-3 py-1.5 text-xs">
              <span className="inline-flex items-center gap-1.5 truncate font-medium text-blue-700 dark:text-blue-300">
                <FileText className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
                <span className="truncate">{attachment.fileName}</span>
                <span className="opacity-75">({attachment.pageCount} page{attachment.pageCount > 1 ? 's' : ''} • Private session only)</span>
              </span>
              <button
                type="button"
                onClick={() => setAttachment(null)}
                className="rounded p-0.5 text-blue-600 hover:bg-blue-100 dark:hover:bg-blue-900"
                aria-label="Remove attached file"
              >
                <X className="h-3.5 w-3.5" aria-hidden="true" />
              </button>
            </div>
          )}
          {imageAnalysisNotice && (
            <div className={`rounded-xl border p-3 text-xs space-y-1 ${
              imageAnalysisNotice.supported
                ? 'border-emerald-200 dark:border-emerald-900 bg-emerald-50/70 dark:bg-emerald-950/30'
                : 'border-amber-200 dark:border-amber-900 bg-amber-50/80 dark:bg-amber-950/40'
            }`}>
              <div className="flex items-center justify-between gap-2">
                <span className="font-semibold">
                  Image Check ({imageAnalysisNotice.fileName} • {imageAnalysisNotice.modelUsed})
                </span>
                <button
                  type="button"
                  onClick={() => setImageAnalysisNotice(null)}
                  className="rounded p-0.5 hover:bg-black/10"
                  aria-label="Close image notice"
                >
                  <X className="h-3.5 w-3.5" aria-hidden="true" />
                </button>
              </div>
              <MarkdownRenderer content={imageAnalysisNotice.content} className="text-xs" />
            </div>
          )}
          <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-[var(--text-secondary)]">
            <label className="inline-flex items-center gap-1.5">
              <span>Input language:</span>
              <select
                aria-label="Manual source language override"
                value={manualSourceLanguage}
                onChange={(e) => setManualSourceLanguage(e.target.value)}
                className="rounded-md border border-[var(--border-subtle)] bg-[var(--bg-page)] px-2 py-1 text-xs"
              >
                <option value="auto">Auto-Detect (Recommended)</option>
                {languages.map((l) => (
                  <option key={l.code} value={l.code}>
                    {l.name} ({l.nativeName})
                  </option>
                ))}
              </select>
            </label>
            {listening && (
              <span className="inline-flex items-center gap-1.5 text-red-600 dark:text-red-400 font-semibold animate-pulse">
                ● Listening... speak now (preview appears below before sending)
              </span>
            )}
          </div>

          <div className="flex items-end gap-2">
            <input
              ref={fileInputRef}
              type="file"
              accept=".pdf,.txt,.md,.csv,.json,image/png,image/jpeg,image/webp"
              onChange={handleAttachmentSelect}
              className="hidden"
            />
            <button
              type="button"
              onClick={() => fileInputRef.current?.click()}
              disabled={uploadingFile || sending}
              className="shrink-0 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-page)] p-3 text-[var(--text-secondary)] hover:text-blue-600 disabled:opacity-50 transition"
              title="Attach PDF/Text file for private Q&A or upload image to check vision analysis"
              aria-label="Attach file or image"
            >
              <Paperclip className="h-5 w-5" aria-hidden="true" />
            </button>
            <button
              type="button"
              onClick={toggleVoiceInput}
              className={`shrink-0 rounded-xl border p-3 transition ${
                listening
                  ? 'border-red-500 bg-red-50 dark:bg-red-950/60 text-red-600'
                  : 'border-[var(--border-subtle)] bg-[var(--bg-page)] text-[var(--text-secondary)] hover:text-blue-600'
              }`}
              title={listening ? 'Stop voice recording' : 'Speak question using microphone'}
              aria-label={listening ? 'Stop voice recording' : 'Start voice input'}
            >
              {listening ? <MicOff className="h-5 w-5" aria-hidden="true" /> : <Mic className="h-5 w-5" aria-hidden="true" />}
            </button>

            <textarea
              rows={2}
              value={inputText}
              onChange={(e) => {
                setInputText(e.target.value);
                if (!e.target.value) setInputMode('TEXT');
              }}
              onKeyDown={(e) => {
                if (e.key === 'Enter' && !e.shiftKey && !e.nativeEvent.isComposing) {
                  e.preventDefault();
                  handleSend();
                }
              }}
              placeholder="Ask anything in Tamil, English, Hindi, Telugu, Malayalam, or attach a file..."
              aria-label="Chat message input"
              className="flex-1 min-w-0 resize-none rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3.5 py-2.5 text-base leading-snug"
            />

            {sending ? (
              <button
                type="button"
                onClick={handleStopGeneration}
                className="shrink-0 inline-flex items-center gap-1.5 rounded-xl bg-red-600 px-4 py-3 text-sm font-semibold text-white hover:bg-red-700 transition"
              >
                <StopCircle className="h-4 w-4" aria-hidden="true" />
                <span className="hidden sm:inline">Stop</span>
              </button>
            ) : (
              <button
                type="submit"
                disabled={!inputText.trim() || uploadingFile}
                className="shrink-0 inline-flex items-center gap-1.5 rounded-xl bg-blue-600 px-4 py-3 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50 transition"
              >
                <Send className="h-4 w-4" aria-hidden="true" />
                <span className="hidden sm:inline">Send</span>
              </button>
            )}
          </div>
        </form>
      </div>

      {/* Report Incorrect Modal */}
      {reportTarget && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4">
          <div className="w-full max-w-md rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 shadow-xl space-y-4">
            <h2 className="text-base font-bold flex items-center gap-2">
              <Flag className="h-4 w-4 text-red-500" /> Report Incorrect Answer
            </h2>
            <p className="text-xs text-[var(--text-secondary)]">
              Explain what was inaccurate or missing so administrators can update the verified knowledge base.
            </p>
            <textarea
              rows={3}
              value={reportComment}
              onChange={(e) => setReportComment(e.target.value)}
              placeholder="Describe the issue..."
              className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] p-3 text-sm"
            />
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setReportTarget(null)}
                className="rounded-xl border border-[var(--border-subtle)] px-3.5 py-2 text-xs font-semibold"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => handleFeedback(reportTarget.id, 'NOT_HELPFUL', true, reportComment)}
                className="rounded-xl bg-red-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-red-700"
              >
                Submit Report
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Human Support Escalation Modal */}
      {supportTarget && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4">
          <form
            onSubmit={handleCreateSupportTicket}
            className="w-full max-w-md rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 shadow-xl space-y-4"
          >
            <h2 className="text-base font-bold flex items-center gap-2">
              <HelpCircle className="h-4 w-4 text-blue-600" /> Escalate to Human Support
            </h2>
            <div>
              <label htmlFor="sup-subj" className="block text-xs font-medium mb-1">
                Subject
              </label>
              <input
                id="sup-subj"
                type="text"
                required
                value={supportSubject}
                onChange={(e) => setSupportSubject(e.target.value)}
                className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label htmlFor="sup-desc" className="block text-xs font-medium mb-1">
                Details
              </label>
              <textarea
                id="sup-desc"
                rows={4}
                required
                value={supportDesc}
                onChange={(e) => setSupportDesc(e.target.value)}
                className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] p-3 text-sm"
              />
            </div>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setSupportTarget(null)}
                className="rounded-xl border border-[var(--border-subtle)] px-3.5 py-2 text-xs font-semibold"
              >
                Cancel
              </button>
              <button
                type="submit"
                className="rounded-xl bg-blue-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-blue-700"
              >
                Submit Support Ticket
              </button>
            </div>
          </form>
        </div>
      )}
    </AppShell>
  );
}
