import React from 'react';
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom';
import {
  Bell,
  BookOpen,
  ClipboardCheck,
  EyeOff,
  GraduationCap,
  Home,
  MessageSquare,
  Moon,
  Settings,
  Sparkles,
  Sun,
  Trash2,
  User,
  Users,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useTheme } from '../context/ThemeContext';
import { useNotifications } from '../hooks/useNotifications';
import { Avatar } from '../components/Avatar';

const PRIMARY_NAV = [
  { to: '/', label: 'Home', icon: Home, end: true },
  { to: '/community', label: 'Community', icon: MessageSquare },
  { to: '/learnings', label: 'Learnings', icon: GraduationCap },
  { to: '/mentors', label: 'Mentors', icon: Users },
  { to: '/profile', label: 'Profile', icon: User },
];

const SECONDARY_NAV = [
  { to: '/my-courses', label: 'My Courses', icon: BookOpen },
  { to: '/mentor-approvals', label: 'Topic Approvals', icon: ClipboardCheck },
  { to: '/community/hidden', label: 'Hidden Posts', icon: EyeOff },
  { to: '/recently-deleted', label: 'Recently Deleted', icon: Trash2 },
  { to: '/assistant', label: 'AI Assistant', icon: Sparkles },
  { to: '/settings', label: 'Settings', icon: Settings },
];

export const AppLayout: React.FC = () => {
  const { user, imageVersion } = useAuth();
  const { isDark, toggleTheme } = useTheme();
  const { unreadCount } = useNotifications(user?.id);
  const navigate = useNavigate();

  return (
    <div className="flex min-h-screen bg-app-bg text-app-fg">
      {/* Desktop Sidebar */}
      <aside className="sticky top-0 hidden h-screen w-64 shrink-0 flex-col border-r border-app-border bg-app-surface lg:flex">
        <Link to="/" className="flex items-center gap-3 px-6 py-5">
          <img src="/logo.jpg" alt="SkillShareX" className="h-9 w-9 rounded-xl object-cover shadow-sm" />
          <div>
            <span className="block text-lg font-extrabold tracking-tight text-app-fg">
              SkillShare<span className="text-[#544DCA] dark:text-[#9D96FF]">X</span>
            </span>
            <span className="block text-[11px] font-medium text-app-muted">Peer-to-Peer Learning</span>
          </div>
        </Link>

        <nav className="flex-1 space-y-1 overflow-y-auto px-3 py-2">
          <p className="px-3 pb-1.5 text-[11px] font-semibold uppercase tracking-wider text-app-muted">
            Discover
          </p>
          {PRIMARY_NAV.map(({ to, label, icon: Icon, end }) => (
            <NavLink
              key={to}
              to={to}
              end={end}
              className={({ isActive }) =>
                `flex items-center gap-3 rounded-xl px-3.5 py-2.5 text-sm font-medium transition ${
                  isActive
                    ? 'bg-primary-container font-semibold text-primary'
                    : 'text-app-muted hover:bg-app-surface-variant hover:text-app-fg'
                }`
              }
            >
              <Icon className="h-5 w-5" />
              <span>{label}</span>
            </NavLink>
          ))}

          <p className="px-3 pb-1.5 pt-5 text-[11px] font-semibold uppercase tracking-wider text-app-muted">
            Workspace
          </p>
          {SECONDARY_NAV.map(({ to, label, icon: Icon }) => (
            <NavLink
              key={to}
              to={to}
              className={({ isActive }) =>
                `flex items-center gap-3 rounded-xl px-3.5 py-2.5 text-sm font-medium transition ${
                  isActive
                    ? 'bg-primary-container font-semibold text-primary'
                    : 'text-app-muted hover:bg-app-surface-variant hover:text-app-fg'
                }`
              }
            >
              <Icon className="h-5 w-5" />
              <span>{label}</span>
            </NavLink>
          ))}
        </nav>

        <div className="border-t border-app-border p-4">
          <Link
            to="/profile"
            className="flex items-center gap-3 rounded-xl p-2 transition hover:bg-app-surface-variant"
          >
            <Avatar src={user?.profile_image} name={user?.full_name} size="sm" version={imageVersion} />
            <div className="min-w-0 flex-1">
              <p className="truncate text-sm font-semibold text-app-fg">{user?.full_name || 'Member'}</p>
              <p className="truncate text-xs capitalize text-app-muted">{user?.role || 'mentor'}</p>
            </div>
          </Link>
        </div>
      </aside>

      {/* Main Content Area */}
      <div className="flex min-w-0 flex-1 flex-col">
        {/* Top Navbar */}
        <header className="sticky top-0 z-30 flex h-16 items-center justify-between gap-4 border-b border-app-border bg-app-surface/90 px-4 backdrop-blur md:px-6">
          <Link to="/" className="flex items-center gap-2.5 lg:hidden">
            <img src="/logo.jpg" alt="SkillShareX" className="h-8 w-8 rounded-lg object-cover shadow-sm" />
            <span className="text-base font-extrabold text-app-fg">
              SkillShare<span className="text-[#544DCA] dark:text-[#9D96FF]">X</span>
            </span>
          </Link>

          {/* Tablet quick links */}
          <nav className="hidden items-center gap-1 md:flex lg:hidden">
            {PRIMARY_NAV.map(({ to, label, end }) => (
              <NavLink
                key={to}
                to={to}
                end={end}
                className={({ isActive }) =>
                  `rounded-lg px-3 py-1.5 text-sm font-medium transition ${
                    isActive
                      ? 'bg-primary-container text-primary'
                      : 'text-app-muted hover:bg-app-surface-variant hover:text-app-fg'
                  }`
                }
              >
                {label}
              </NavLink>
            ))}
          </nav>

          <div className="hidden lg:block" />

          {/* Right actions */}
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={toggleTheme}
              className="rounded-xl p-2 text-app-muted transition hover:bg-app-surface-variant hover:text-app-fg"
              aria-label={isDark ? 'Switch to light mode' : 'Switch to dark mode'}
              title={isDark ? 'Light Mode' : 'Dark Mode'}
            >
              {isDark ? <Sun className="h-5 w-5" /> : <Moon className="h-5 w-5" />}
            </button>

            <button
              type="button"
              onClick={() => navigate('/notifications')}
              className="relative rounded-xl p-2 text-app-muted transition hover:bg-app-surface-variant hover:text-app-fg"
              aria-label="Notifications"
            >
              <Bell className="h-5 w-5" />
              {unreadCount > 0 && (
                <span className="absolute right-1 top-1 flex h-4 min-w-[16px] items-center justify-center rounded-full bg-red-500 px-1 text-[10px] font-bold text-white">
                  {unreadCount > 99 ? '99+' : unreadCount}
                </span>
              )}
            </button>

            <Link
              to="/settings"
              className="hidden rounded-xl p-2 text-app-muted transition hover:bg-app-surface-variant hover:text-app-fg sm:inline-flex lg:hidden"
              aria-label="Settings"
            >
              <Settings className="h-5 w-5" />
            </Link>

            <Link to="/profile" className="ml-1 flex items-center gap-2">
              <Avatar src={user?.profile_image} name={user?.full_name} size="sm" version={imageVersion} />
            </Link>
          </div>
        </header>

        {/* Page body */}
        <main className="mx-auto w-full max-w-6xl flex-1 px-4 py-6 pb-24 md:px-6 lg:pb-8">
          <Outlet />
        </main>
      </div>

      {/* Floating AI Assistant Button */}
      <Link
        to="/assistant"
        title="SkillShareX AI Assistant"
        aria-label="Open AI Assistant"
        className="fixed bottom-20 right-4 z-30 flex h-14 w-14 items-center justify-center rounded-full bg-brand-ai text-white shadow-fab transition hover:scale-105 lg:bottom-6 lg:right-6"
      >
        <img src="/ai_chat.png" alt="AI" className="h-7 w-7 object-contain" />
      </Link>

      {/* Mobile Bottom Navigation (matches Android BottomNavBar) */}
      <nav className="fixed inset-x-0 bottom-0 z-30 flex items-center justify-around border-t border-app-border bg-app-surface px-1 py-2 md:hidden">
        {PRIMARY_NAV.map(({ to, label, icon: Icon, end }) => (
          <NavLink
            key={to}
            to={to}
            end={end}
            className={({ isActive }) =>
              `flex flex-col items-center gap-0.5 rounded-xl px-3 py-1.5 text-[11px] font-medium transition ${
                isActive ? 'text-primary' : 'text-app-muted'
              }`
            }
          >
            {({ isActive }) => (
              <>
                <span
                  className={`flex h-7 w-11 items-center justify-center rounded-full transition ${
                    isActive ? 'bg-primary-container' : ''
                  }`}
                >
                  <Icon className="h-5 w-5" />
                </span>
                <span>{label === 'Community' ? 'Commu' : label}</span>
              </>
            )}
          </NavLink>
        ))}
      </nav>
    </div>
  );
};
