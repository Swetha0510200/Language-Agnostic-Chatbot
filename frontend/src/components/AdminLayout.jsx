import { Link, useLocation } from 'react-router-dom';
import {
  Activity,
  FileCheck2,
  Globe,
  HelpCircle,
  LayoutDashboard,
  LifeBuoy,
  MessageSquareWarning,
  Settings,
  Users,
} from 'lucide-react';
import AppShell from './AppShell';

const ADMIN_TABS = [
  { to: '/admin', label: 'Overview', icon: LayoutDashboard, exact: true },
  { to: '/admin/documents', label: 'Documents', icon: FileCheck2 },
  { to: '/admin/users', label: 'Users', icon: Users },
  { to: '/admin/feedback', label: 'Feedback', icon: MessageSquareWarning },
  { to: '/admin/languages', label: 'Languages', icon: Globe },
  { to: '/admin/faqs', label: 'FAQs & Sources', icon: HelpCircle },
  { to: '/admin/support', label: 'Support Tickets', icon: LifeBuoy },
  { to: '/admin/logs', label: 'Activity Logs', icon: Activity },
  { to: '/admin/settings', label: 'Settings', icon: Settings },
];

export default function AdminLayout({ title, subtitle, children }) {
  const location = useLocation();

  return (
    <AppShell>
      <div className="border-b border-[var(--border-subtle)] bg-[var(--bg-surface)] px-4 pt-4 sm:px-8">
        <div className="mx-auto max-w-7xl">
          <h1 className="text-xl sm:text-2xl font-bold tracking-tight">{title}</h1>
          {subtitle && <p className="mt-0.5 text-xs sm:text-sm text-[var(--text-secondary)]">{subtitle}</p>}

          <nav className="mt-4 flex gap-1 overflow-x-auto pb-2" aria-label="Admin sections">
            {ADMIN_TABS.map((tab) => {
              const Icon = tab.icon;
              const active = tab.exact
                ? location.pathname === tab.to
                : location.pathname.startsWith(tab.to);
              return (
                <Link
                  key={tab.to}
                  to={tab.to}
                  className={`inline-flex shrink-0 items-center gap-1.5 rounded-lg px-3 py-1.5 text-xs font-semibold transition ${
                    active
                      ? 'bg-blue-600 text-white'
                      : 'text-[var(--text-secondary)] hover:bg-[var(--bg-elevated)] hover:text-[var(--text-primary)]'
                  }`}
                >
                  <Icon className="h-3.5 w-3.5" />
                  <span>{tab.label}</span>
                </Link>
              );
            })}
          </nav>
        </div>
      </div>

      <div className="scroll-region flex-1 p-4 sm:p-8">
        <div className="mx-auto max-w-7xl space-y-6">{children}</div>
      </div>
    </AppShell>
  );
}
