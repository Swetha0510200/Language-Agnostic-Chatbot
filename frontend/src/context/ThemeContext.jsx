import { createContext, useContext, useEffect, useState } from 'react';

const ThemeContext = createContext(null);

function getSystemDark() {
  return typeof window !== 'undefined' && window.matchMedia('(prefers-color-scheme: dark)').matches;
}

export function ThemeProvider({ children }) {
  const [preference, setPreference] = useState(() => {
    try {
      return localStorage.getItem('color-scheme') || 'system';
    } catch {
      return 'system';
    }
  });

  const [systemDark, setSystemDark] = useState(getSystemDark);

  useEffect(() => {
    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    const handler = (e) => setSystemDark(e.matches);
    mq.addEventListener('change', handler);
    return () => mq.removeEventListener('change', handler);
  }, []);

  useEffect(() => {
    const meta = document.querySelector('meta[name="color-scheme"]');
    const content = preference === 'system' ? 'light dark' : preference;
    if (meta) meta.setAttribute('content', content);
    try {
      if (preference === 'system') {
        localStorage.removeItem('color-scheme');
      } else {
        localStorage.setItem('color-scheme', preference);
      }
    } catch {}
  }, [preference]);

  useEffect(() => {
    const onStorage = (e) => {
      if (e.key === 'color-scheme') {
        setPreference(e.newValue || 'system');
      }
    };
    window.addEventListener('storage', onStorage);
    return () => window.removeEventListener('storage', onStorage);
  }, []);

  const isDark = preference === 'dark' || (preference === 'system' && systemDark);

  const toggleQuick = () => {
    const target = isDark ? 'light' : 'dark';
    const matchesSystem = (target === 'dark' && systemDark) || (target === 'light' && !systemDark);
    setPreference(matchesSystem ? 'system' : target);
  };

  return (
    <ThemeContext.Provider value={{ preference, setPreference, isDark, systemDark, toggleQuick }}>
      {children}
    </ThemeContext.Provider>
  );
}

export function useTheme() {
  const ctx = useContext(ThemeContext);
  if (!ctx) throw new Error('useTheme must be used inside ThemeProvider');
  return ctx;
}
