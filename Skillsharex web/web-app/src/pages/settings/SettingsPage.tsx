import React, { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  Bell,
  ChevronRight,
  HelpCircle,
  Info,
  KeyRound,
  LogOut,
  Moon,
  Sun,
  User,
} from 'lucide-react';
import { getProfile } from '../../api/profile';
import { updateNotificationPreference } from '../../api/notifications';
import { extractErrorMessage } from '../../api/client';
import { useAuth } from '../../context/AuthContext';
import { useTheme } from '../../context/ThemeContext';
import { useToast } from '../../context/ToastContext';
import { Modal } from '../../components/Modal';

export const SettingsPage: React.FC = () => {
  const { user, logout } = useAuth();
  const { isDark, toggleTheme } = useTheme();
  const { showToast } = useToast();
  const navigate = useNavigate();

  const [notifEnabled, setNotifEnabled] = useState(true);
  const [showLogoutModal, setShowLogoutModal] = useState(false);

  useEffect(() => {
    if (!user?.id) return;
    getProfile(user.id)
      .then((res) => {
        if (res.ok && res.data) {
          setNotifEnabled(res.data.notifications_enabled);
        }
      })
      .catch(() => {});
  }, [user?.id]);

  const handleToggleNotif = async () => {
    if (!user?.id) return;
    const next = !notifEnabled;
    setNotifEnabled(next);
    try {
      const res = await updateNotificationPreference(user.id, next);
      if (res.ok) {
        showToast(next ? 'Notifications enabled.' : 'Notifications muted.', 'info');
      } else {
        setNotifEnabled(!next);
        showToast(res.message, 'error');
      }
    } catch (err) {
      setNotifEnabled(!next);
      showToast(extractErrorMessage(err), 'error');
    }
  };

  const handleLogout = async () => {
    setShowLogoutModal(false);
    await logout();
    navigate('/login', { replace: true });
  };

  return (
    <div className="mx-auto max-w-2xl space-y-6">
      <div>
        <h1 className="text-2xl font-extrabold text-app-fg">Settings</h1>
        <p className="mt-1 text-sm text-app-muted">Manage your account, appearance, and preferences.</p>
      </div>

      {/* Account */}
      <section className="card divide-y divide-app-border overflow-hidden">
        <p className="px-5 pt-4 pb-2 text-xs font-bold uppercase tracking-wider text-app-muted">
          Account
        </p>
        <Link to="/profile/edit" className="flex items-center gap-3 px-5 py-4 transition hover:bg-app-surface-variant/60">
          <User className="h-5 w-5 text-primary" />
          <span className="flex-1 text-sm font-semibold text-app-fg">Edit Profile</span>
          <ChevronRight className="h-4 w-4 text-app-muted" />
        </Link>
        <Link to="/settings/change-password" className="flex items-center gap-3 px-5 py-4 transition hover:bg-app-surface-variant/60">
          <KeyRound className="h-5 w-5 text-primary" />
          <span className="flex-1 text-sm font-semibold text-app-fg">Change Password (OTP)</span>
          <ChevronRight className="h-4 w-4 text-app-muted" />
        </Link>
      </section>

      {/* Preferences */}
      <section className="card divide-y divide-app-border overflow-hidden">
        <p className="px-5 pt-4 pb-2 text-xs font-bold uppercase tracking-wider text-app-muted">
          Preferences
        </p>

        <div className="flex items-center gap-3 px-5 py-4">
          <Bell className="h-5 w-5 text-primary" />
          <div className="flex-1">
            <p className="text-sm font-semibold text-app-fg">Notifications</p>
            <p className="text-xs text-app-muted">Receive alerts for courses, approvals, and community replies</p>
          </div>
          <button
            type="button"
            role="switch"
            aria-checked={notifEnabled}
            onClick={handleToggleNotif}
            className={`relative h-6 w-11 rounded-full transition ${
              notifEnabled ? 'bg-[#544DCA]' : 'bg-app-outline/50'
            }`}
          >
            <span
              className={`absolute top-0.5 h-5 w-5 rounded-full bg-white shadow transition ${
                notifEnabled ? 'left-5' : 'left-0.5'
              }`}
            />
          </button>
        </div>

        <div className="flex items-center gap-3 px-5 py-4">
          {isDark ? <Moon className="h-5 w-5 text-primary" /> : <Sun className="h-5 w-5 text-primary" />}
          <div className="flex-1">
            <p className="text-sm font-semibold text-app-fg">Dark Mode</p>
            <p className="text-xs text-app-muted">Saved locally across refreshes</p>
          </div>
          <button
            type="button"
            role="switch"
            aria-checked={isDark}
            onClick={toggleTheme}
            className={`relative h-6 w-11 rounded-full transition ${
              isDark ? 'bg-[#9D96FF]' : 'bg-app-outline/50'
            }`}
          >
            <span
              className={`absolute top-0.5 h-5 w-5 rounded-full bg-white shadow transition ${
                isDark ? 'left-5' : 'left-0.5'
              }`}
            />
          </button>
        </div>
      </section>

      {/* Support */}
      <section className="card divide-y divide-app-border overflow-hidden">
        <p className="px-5 pt-4 pb-2 text-xs font-bold uppercase tracking-wider text-app-muted">
          Support
        </p>
        <Link to="/settings/help" className="flex items-center gap-3 px-5 py-4 transition hover:bg-app-surface-variant/60">
          <HelpCircle className="h-5 w-5 text-primary" />
          <span className="flex-1 text-sm font-semibold text-app-fg">Help & Feedback</span>
          <ChevronRight className="h-4 w-4 text-app-muted" />
        </Link>
        <Link to="/settings/about" className="flex items-center gap-3 px-5 py-4 transition hover:bg-app-surface-variant/60">
          <Info className="h-5 w-5 text-primary" />
          <span className="flex-1 text-sm font-semibold text-app-fg">About SkillShareX</span>
          <ChevronRight className="h-4 w-4 text-app-muted" />
        </Link>
      </section>

      {/* Logout */}
      <button
        type="button"
        onClick={() => setShowLogoutModal(true)}
        className="card flex w-full items-center gap-3 px-5 py-4 text-left text-sm font-bold text-red-600 transition hover:bg-red-50 dark:text-red-400 dark:hover:bg-red-950/30"
      >
        <LogOut className="h-5 w-5" />
        Logout
      </button>

      <Modal open={showLogoutModal} onClose={() => setShowLogoutModal(false)} title="Logout">
        <p className="text-sm text-app-muted">Are you sure you want to log out of SkillShareX?</p>
        <div className="mt-5 flex justify-end gap-2">
          <button type="button" onClick={() => setShowLogoutModal(false)} className="btn-secondary">
            Cancel
          </button>
          <button
            type="button"
            onClick={handleLogout}
            className="rounded-xl bg-red-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-red-700"
          >
            Logout
          </button>
        </div>
      </Modal>
    </div>
  );
};
