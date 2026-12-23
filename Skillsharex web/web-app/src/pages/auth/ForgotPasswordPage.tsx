import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { CheckCircle2, Eye, EyeOff, Loader2 } from 'lucide-react';
import { requestPasswordOtp, updatePasswordWithOtp, verifyPasswordOtp } from '../../api/auth';
import { extractErrorMessage } from '../../api/client';
import { AuthShell } from './AuthShell';

export const ForgotPasswordPage: React.FC = () => {
  // 0 = email, 1 = verify OTP, 2 = new password, 3 = success
  const [step, setStep] = useState<0 | 1 | 2 | 3>(0);
  const [email, setEmail] = useState('');
  const [otp, setOtp] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);

  const [cooldown, setCooldown] = useState(0);
  const [isLoading, setIsLoading] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');
  const [infoMsg, setInfoMsg] = useState('');

  useEffect(() => {
    if (step !== 1 || cooldown <= 0) return;
    const id = window.setTimeout(() => setCooldown((c) => Math.max(0, c - 1)), 1000);
    return () => window.clearTimeout(id);
  }, [step, cooldown]);

  const handleRequestOtp = async (e?: React.FormEvent) => {
    e?.preventDefault();
    setErrorMsg('');
    setInfoMsg('');
    const cleanEmail = email.trim().toLowerCase();
    if (!cleanEmail) {
      setErrorMsg('Please enter your registered email address.');
      return;
    }

    setIsLoading(true);
    try {
      const res = await requestPasswordOtp(cleanEmail, 'forgot_password');
      if (res.ok) {
        setEmail(cleanEmail);
        setOtp('');
        setStep(1);
        setCooldown(Number(res.data?.resend_cooldown ?? 60));
        setInfoMsg(res.message);
      } else {
        setErrorMsg(res.message);
        if (res.data?.retry_after) setCooldown(Number(res.data.retry_after));
      }
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    } finally {
      setIsLoading(false);
    }
  };

  const handleVerifyOtp = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg('');
    setInfoMsg('');
    if (!/^\d{6}$/.test(otp)) {
      setErrorMsg('Please enter the 6-digit OTP.');
      return;
    }

    setIsLoading(true);
    try {
      const res = await verifyPasswordOtp(email, otp, 'forgot_password');
      if (res.ok) {
        setStep(2);
        setInfoMsg('OTP verified. Set your new password below.');
      } else {
        setErrorMsg(res.message);
      }
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    } finally {
      setIsLoading(false);
    }
  };

  const handleUpdatePassword = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg('');
    setInfoMsg('');
    if (newPassword.length < 6) {
      setErrorMsg('Password must be at least 6 characters.');
      return;
    }
    if (newPassword !== confirmPassword) {
      setErrorMsg('Passwords do not match.');
      return;
    }

    setIsLoading(true);
    try {
      const res = await updatePasswordWithOtp({
        email,
        otp,
        new_password: newPassword,
        confirm_password: confirmPassword,
        purpose: 'forgot_password',
      });
      if (res.ok) {
        setStep(3);
      } else {
        setErrorMsg(res.message);
      }
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    } finally {
      setIsLoading(false);
    }
  };

  const subtitle =
    step === 0
      ? 'Enter your registered email to receive a 6-digit OTP.'
      : step === 1
      ? `Enter the 6-digit OTP sent to ${email}.`
      : step === 2
      ? 'Create and confirm your new password.'
      : 'Your password has been updated successfully.';

  return (
    <AuthShell title="Reset Your Password" subtitle={subtitle}>
      {step === 0 && (
        <form onSubmit={handleRequestOtp} className="space-y-4">
          <div>
            <label className="mb-1.5 block text-xs font-semibold text-app-muted">Email Address</label>
            <input
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="you@example.com"
              disabled={isLoading}
              className="input-field"
            />
          </div>
          {errorMsg && (
            <div className="rounded-xl border border-red-200 bg-app-error-container px-3.5 py-2.5 text-sm text-app-error-container-fg dark:border-red-900">
              {errorMsg}
            </div>
          )}
          <button type="submit" disabled={isLoading} className="btn-primary w-full py-3">
            {isLoading ? <Loader2 className="h-4 w-4 animate-spin" /> : null}
            Send OTP
          </button>
          <p className="text-center text-sm">
            <Link to="/login" className="font-semibold text-primary hover:underline">
              Back to Login
            </Link>
          </p>
        </form>
      )}

      {step === 1 && (
        <form onSubmit={handleVerifyOtp} className="space-y-4">
          <div>
            <label className="mb-1.5 block text-xs font-semibold text-app-muted">6-Digit OTP</label>
            <input
              type="text"
              inputMode="numeric"
              value={otp}
              onChange={(e) => setOtp(e.target.value.replace(/\D/g, '').slice(0, 6))}
              placeholder="000000"
              disabled={isLoading}
              className="input-field text-center text-xl font-bold tracking-[0.4em]"
            />
          </div>
          {infoMsg && (
            <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-3.5 py-2.5 text-sm text-emerald-800 dark:border-emerald-900 dark:bg-emerald-950/50 dark:text-emerald-200">
              {infoMsg}
            </div>
          )}
          {errorMsg && (
            <div className="rounded-xl border border-red-200 bg-app-error-container px-3.5 py-2.5 text-sm text-app-error-container-fg dark:border-red-900">
              {errorMsg}
            </div>
          )}
          <button type="submit" disabled={isLoading} className="btn-primary w-full py-3">
            {isLoading ? <Loader2 className="h-4 w-4 animate-spin" /> : null}
            Verify OTP
          </button>
          <div className="flex items-center justify-between text-sm">
            <button type="button" onClick={() => setStep(0)} className="text-app-muted hover:text-app-fg">
              Change email
            </button>
            <button
              type="button"
              disabled={isLoading || cooldown > 0}
              onClick={() => handleRequestOtp()}
              className="font-semibold text-primary disabled:opacity-50"
            >
              {cooldown > 0 ? `Resend in ${cooldown}s` : 'Resend OTP'}
            </button>
          </div>
        </form>
      )}

      {step === 2 && (
        <form onSubmit={handleUpdatePassword} className="space-y-4">
          <div>
            <label className="mb-1.5 block text-xs font-semibold text-app-muted">New Password</label>
            <div className="relative">
              <input
                type={showPassword ? 'text' : 'password'}
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                placeholder="At least 6 characters"
                disabled={isLoading}
                className="input-field pr-11"
              />
              <button
                type="button"
                onClick={() => setShowPassword((v) => !v)}
                className="absolute right-3 top-1/2 -translate-y-1/2 text-app-muted"
              >
                {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
              </button>
            </div>
          </div>
          <div>
            <label className="mb-1.5 block text-xs font-semibold text-app-muted">Confirm Password</label>
            <input
              type={showPassword ? 'text' : 'password'}
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
              placeholder="Re-enter new password"
              disabled={isLoading}
              className="input-field"
            />
          </div>
          {errorMsg && (
            <div className="rounded-xl border border-red-200 bg-app-error-container px-3.5 py-2.5 text-sm text-app-error-container-fg dark:border-red-900">
              {errorMsg}
            </div>
          )}
          <button type="submit" disabled={isLoading} className="btn-primary w-full py-3">
            {isLoading ? <Loader2 className="h-4 w-4 animate-spin" /> : null}
            Update Password
          </button>
        </form>
      )}

      {step === 3 && (
        <div className="flex flex-col items-center gap-4 text-center">
          <div className="flex h-14 w-14 items-center justify-center rounded-full bg-emerald-100 text-emerald-600 dark:bg-emerald-900/40 dark:text-emerald-400">
            <CheckCircle2 className="h-8 w-8" />
          </div>
          <p className="text-sm text-app-muted">You can now log in with your new password.</p>
          <Link to="/login" className="btn-primary w-full py-3">
            Go to Login
          </Link>
        </div>
      )}
    </AuthShell>
  );
};
