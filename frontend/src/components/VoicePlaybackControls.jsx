import { useEffect, useRef, useState } from 'react';
import { Pause, Play, Square, Volume2 } from 'lucide-react';
import api from '../api/client';
import { getBcp47Tag } from './LanguageBadge';

export default function VoicePlaybackControls({ text, languageCode, languages = [] }) {
  const [status, setStatus] = useState('idle'); // idle | speaking | paused | loading
  const [notice, setNotice] = useState('');
  const audioRef = useRef(null);
  const utteranceRef = useRef(null);

  const browserSupported = typeof window !== 'undefined' && 'speechSynthesis' in window;

  useEffect(() => {
    return () => {
      if (browserSupported) {
        window.speechSynthesis.cancel();
      }
      if (audioRef.current) {
        audioRef.current.pause();
      }
    };
  }, [browserSupported]);

  const stopPlayback = () => {
    if (browserSupported) {
      window.speechSynthesis.cancel();
    }
    if (audioRef.current) {
      audioRef.current.pause();
      audioRef.current.currentTime = 0;
      audioRef.current = null;
    }
    setStatus('idle');
  };

  const handlePlay = async () => {
    if (!text) return;
    setNotice('');

    if (status === 'paused') {
      if (audioRef.current) {
        audioRef.current.play();
        setStatus('speaking');
        return;
      }
      if (browserSupported && window.speechSynthesis.paused) {
        window.speechSynthesis.resume();
        setStatus('speaking');
        return;
      }
    }

    stopPlayback();
    setStatus('loading');

    try {
      const { data } = await api.post('/speech/synthesize', {
        text: text.slice(0, 1200),
        languageCode: languageCode || 'en',
        gender: 'female',
      });

      if (data.externalServiceUsed && data.audioBase64) {
        const audio = new Audio(`data:${data.mimeType || 'audio/wav'};base64,${data.audioBase64}`);
        audioRef.current = audio;
        audio.onended = () => setStatus('idle');
        audio.onerror = () => {
          setStatus('idle');
          setNotice('Audio playback error.');
        };
        await audio.play();
        setStatus('speaking');
        return;
      }
    } catch {
      // Fall back cleanly to browser SpeechSynthesis below
    }

    if (!browserSupported) {
      setStatus('idle');
      setNotice('Text-to-Speech is not supported in this browser.');
      return;
    }

    const cleanText = text.replace(/\[[^\]]+\]/g, '').replace(/[•*#]/g, '');
    const utterance = new SpeechSynthesisUtterance(cleanText);
    const bcp47 = getBcp47Tag(languageCode, languages);
    utterance.lang = bcp47;

    const voices = window.speechSynthesis.getVoices();
    const matchedVoice =
      voices.find((v) => v.lang.toLowerCase() === bcp47.toLowerCase()) ||
      voices.find((v) => v.lang.toLowerCase().startsWith((languageCode || 'en').toLowerCase()));
    if (matchedVoice) {
      utterance.voice = matchedVoice;
    } else if (voices.length > 0 && (languageCode || 'en').toLowerCase() !== 'en') {
      setNotice(`No native ${bcp47} TTS voice installed in this browser/OS; playback may fall back to default voice.`);
    }

    utterance.onend = () => setStatus('idle');
    utterance.onerror = () => {
      setStatus('idle');
      setNotice('Browser speech voice unavailable for this language.');
    };

    utteranceRef.current = utterance;
    window.speechSynthesis.speak(utterance);
    setStatus('speaking');
  };

  const handlePause = () => {
    if (audioRef.current) {
      audioRef.current.pause();
      setStatus('paused');
      return;
    }
    if (browserSupported && window.speechSynthesis.speaking) {
      window.speechSynthesis.pause();
      setStatus('paused');
    }
  };

  return (
    <div className="inline-flex flex-wrap items-center gap-1.5">
      {status === 'idle' || status === 'paused' ? (
        <button
          type="button"
          onClick={handlePlay}
          className="inline-flex items-center gap-1 rounded-lg border border-slate-200 dark:border-slate-700 px-2.5 py-1 text-xs font-medium text-slate-700 dark:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800 transition"
          title={status === 'paused' ? 'Resume reading aloud' : 'Read answer aloud'}
        >
          {status === 'paused' ? <Play className="h-3.5 w-3.5" aria-hidden="true" /> : <Volume2 className="h-3.5 w-3.5" aria-hidden="true" />}
          <span>{status === 'paused' ? 'Resume' : 'Listen'}</span>
        </button>
      ) : status === 'loading' ? (
        <span className="inline-flex items-center gap-1 text-xs text-slate-500 px-2 py-1">Preparing audio...</span>
      ) : (
        <button
          type="button"
          onClick={handlePause}
          className="inline-flex items-center gap-1 rounded-lg border border-blue-200 dark:border-blue-800 bg-blue-50 dark:bg-blue-950/50 px-2.5 py-1 text-xs font-medium text-blue-700 dark:text-blue-300 transition"
          title="Pause audio"
        >
          <Pause className="h-3.5 w-3.5" aria-hidden="true" />
          <span>Pause</span>
        </button>
      )}

      {(status === 'speaking' || status === 'paused') && (
        <button
          type="button"
          onClick={stopPlayback}
          className="inline-flex items-center gap-1 rounded-lg border border-slate-200 dark:border-slate-700 px-2 py-1 text-xs font-medium text-slate-600 dark:text-slate-300 hover:bg-red-50 dark:hover:bg-red-950/40 hover:text-red-600 transition"
          title="Stop audio"
        >
          <Square className="h-3 w-3" aria-hidden="true" />
          <span>Stop</span>
        </button>
      )}

      {notice && <span className="text-[11px] text-amber-600 dark:text-amber-400">{notice}</span>}
    </div>
  );
}
