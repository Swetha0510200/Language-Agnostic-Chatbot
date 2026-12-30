import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { AlertCircle, Bot, Eye, EyeOff, UserPlus } from 'lucide-react';
import api from '../api/client';
import { useAuth } from '../context/AuthContext';

export default function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();
  const [languages, setLanguages] = useState([
    { code: 'en', name: 'English', nativeName: 'English' },
    { code: 'ta', name: 'Tamil', nativeName: 'தமிழ்' },
    { code: 'hi', name: 'Hindi', nativeName: 'हिन्दी' },
    { code: 'te', name: 'Telugu', nativeName: 'తెలుగు' },
    { code: 'ml', name: 'Malayalam', nativeName: 'മലയാളം' },
  ]);

  const [form, setForm] = useState({
    fullName: '',
    email: '',
    password: '',
    preferredLanguageCode: 'en',
    secondaryLanguageCode: '',
  });
  const [showPassword, setShowPassword] = useState(false);
  const [fieldErrors, setFieldErrors] = useState({});
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    api
      .get('/languages/public')
      .then((res) => {
        if (Array.isArray(res.data) && res.data.length > 0) {
          setLanguages(res.data);
        }
      })
      .catch(() => {});
  }, []);

  const validateField = (name, value) => {
    if (name === 'fullName') {
      if (!value.trim() || value.trim().length < 2) return 'Full name must be at least 2 characters.';
    }
    if (name === 'email') {
      if (!value.trim()) return 'Email address is required.';
      if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value.trim())) return 'Enter a valid email address.';
    }
    if (name === 'password') {
      if (!value || value.length < 8) return 'Password must be at least 8 characters.';
    }
    return '';
  };

  const handleBlur = (e) => {
    const { name, value } = e.target;
    setFieldErrors((prev) => ({ ...prev, [name]: validateField(name, value) }));
  };

  const handleChange = (e) => {
    const { name, value } = e.target;
    setForm((prev) => ({ ...prev, [name]: value }));
    if (fieldErrors[name]) {
      setFieldErrors((prev) => ({ ...prev, [name]: '' }));
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    const errors = {
      fullName: validateField('fullName', form.fullName),
      email: validateField('email', form.email),
      password: validateField('password', form.password),
    };
    setFieldErrors(errors);
    if (errors.fullName || errors.email || errors.password) {
      return;
    }

    setSubmitting(true);
    try {
      await register({
        fullName: form.fullName.trim(),
        email: form.email.trim(),
        password: form.password,
        preferredLanguageCode: form.preferredLanguageCode,
        secondaryLanguageCode: form.secondaryLanguageCode || null,
      });
      navigate('/chat', { replace: true });
    } catch (err) {
      setError(err.friendlyMessage || err.response?.data?.message || 'Registration failed.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="min-h-dvh flex flex-col justify-center bg-[var(--bg-page)] px-4 py-10">
      <div className="mx-auto w-full max-w-md rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-6 sm:p-8 shadow-lg">
        <div className="mb-6 text-center">
          <Link to="/" className="inline-flex h-11 w-11 items-center justify-center rounded-xl bg-blue-600 text-white shadow-sm">
            <Bot className="h-6 w-6" />
          </Link>
          <h1 className="mt-3 text-2xl font-bold tracking-tight">Create your account</h1>
          <p className="mt-1 text-sm text-[var(--text-secondary)]">
            Choose your preferred language and start asking verified questions
          </p>
        </div>

        {error && (
          <div
            role="alert"
            className="mb-5 flex items-start gap-2.5 rounded-xl border border-red-200 dark:border-red-900 bg-red-50 dark:bg-red-950/50 p-3 text-sm text-red-700 dark:text-red-300"
          >
            <AlertCircle className="h-4.5 w-4.5 shrink-0 mt-0.5" />
            <span>{error}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} noValidate className="space-y-4">
          <div>
            <label htmlFor="reg-name" className="block text-sm font-medium mb-1">
              Full name <span className="text-red-500" aria-hidden="true">*</span>
            </label>
            <input
              id="reg-name"
              name="fullName"
              type="text"
              autoComplete="name"
              required
              value={form.fullName}
              onBlur={handleBlur}
              onChange={handleChange}
              aria-invalid={Boolean(fieldErrors.fullName)}
              className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3.5 py-2.5 text-base"
              placeholder="e.g. Karthik Sundaram"
            />
            {fieldErrors.fullName && (
              <p className="mt-1 text-xs text-red-600 dark:text-red-400">{fieldErrors.fullName}</p>
            )}
          </div>

          <div>
            <label htmlFor="reg-email" className="block text-sm font-medium mb-1">
              Email address <span className="text-red-500" aria-hidden="true">*</span>
            </label>
            <input
              id="reg-email"
              name="email"
              type="email"
              autoComplete="username"
              autoCorrect="off"
              autoCapitalize="none"
              spellCheck="false"
              required
              value={form.email}
              onBlur={handleBlur}
              onChange={handleChange}
              aria-invalid={Boolean(fieldErrors.email)}
              className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3.5 py-2.5 text-base"
              placeholder="you@example.com"
            />
            {fieldErrors.email && (
              <p className="mt-1 text-xs text-red-600 dark:text-red-400">{fieldErrors.email}</p>
            )}
          </div>

          <div>
            <label htmlFor="reg-password" className="block text-sm font-medium mb-1">
              Password <span className="text-red-500" aria-hidden="true">*</span>
            </label>
            <div className="relative">
              <input
                id="reg-password"
                name="password"
                type={showPassword ? 'text' : 'password'}
                autoComplete="new-password"
                minLength={8}
                required
                value={form.password}
                onBlur={handleBlur}
                onChange={handleChange}
                aria-invalid={Boolean(fieldErrors.password)}
                aria-describedby="reg-pass-hint"
                className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3.5 py-2.5 pr-11 text-base"
                placeholder="At least 8 characters"
              />
              <button
                type="button"
                onClick={() => setShowPassword((prev) => !prev)}
                aria-pressed={showPassword}
                aria-label={showPassword ? 'Hide password' : 'Show password'}
                className="absolute right-2.5 top-1/2 -translate-y-1/2 rounded-lg p-1.5 text-slate-500 hover:bg-slate-200/60 dark:hover:bg-slate-800"
              >
                {showPassword ? <EyeOff className="h-4.5 w-4.5" /> : <Eye className="h-4.5 w-4.5" />}
              </button>
            </div>
            <p id="reg-pass-hint" className="mt-1 text-xs text-[var(--text-secondary)]">
              Minimum 8 characters. Stored using BCrypt hashing.
            </p>
            {fieldErrors.password && (
              <p className="mt-1 text-xs text-red-600 dark:text-red-400">{fieldErrors.password}</p>
            )}
          </div>

          <div className="grid gap-3 sm:grid-cols-2">
            <div>
              <label htmlFor="reg-pref-lang" className="block text-sm font-medium mb-1">
                Preferred language
              </label>
              <select
                id="reg-pref-lang"
                name="preferredLanguageCode"
                value={form.preferredLanguageCode}
                onChange={handleChange}
                className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3 py-2.5 text-sm"
              >
                {languages.map((l) => (
                  <option key={l.code} value={l.code}>
                    {l.name} ({l.nativeName})
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label htmlFor="reg-sec-lang" className="block text-sm font-medium mb-1">
                Comparison (optional)
              </label>
              <select
                id="reg-sec-lang"
                name="secondaryLanguageCode"
                value={form.secondaryLanguageCode}
                onChange={handleChange}
                className="w-full rounded-xl border border-slate-300 dark:border-slate-700 bg-[var(--bg-page)] px-3 py-2.5 text-sm"
              >
                <option value="">None</option>
                {languages
                  .filter((l) => l.code !== form.preferredLanguageCode)
                  .map((l) => (
                    <option key={l.code} value={l.code}>
                      {l.name} ({l.nativeName})
                    </option>
                  ))}
              </select>
            </div>
          </div>

          <button
            type="submit"
            disabled={submitting}
            className="flex w-full items-center justify-center gap-2 rounded-xl bg-blue-600 px-4 py-3 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-60 transition"
          >
            <UserPlus className="h-4 w-4" />
            <span>{submitting ? 'Creating account...' : 'Create Account'}</span>
          </button>
        </form>

        <p className="mt-6 text-center text-sm text-[var(--text-secondary)]">
          Already have an account?{' '}
          <Link to="/login" className="font-semibold text-blue-600 dark:text-blue-400 hover:underline">
            Sign in
          </Link>
        </p>
      </div>
    </div>
  );
}
