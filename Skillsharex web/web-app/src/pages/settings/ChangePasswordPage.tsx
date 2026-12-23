import React, { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ArrowLeft, Eye, EyeOff, Loader2 } from 'lucide-react';
import { getProfile } from '../../api/profile';
import { requestPasswordOtp, updatePasswordWithOtp, verifyPasswordOtp } from '../../api/auth';
import { extractErrorMessage } from '../../api/client';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';

export const ChangePasswordPage: React.FC = () => {
  const { user } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();

  const [email, setEmail] = useState(user?.email || '');
  const [step, setStep] = useState<0 | 1 | 2>(0);
  const [otp, setOtp] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [cooldown, setCooldown] = useState(0);
  const [isLoading, setIsLoading] = useState(false);
  const [infoMsg, setInfoMsg] = useState('');
  const [errorMsg, setErrorMsg] = useState('');

  useEffect(() => {
    if (!user?.id) return;
    getProfile(user.id)
      .then((res) => {
        if (res.ok && res.data?.email) setEmail(res.data.email);
      })
      .catch(() => {});
  }, [user?.id]);

  useEffect(() => {
    if (step !== 1 || cooldown <= 0) return;
    const id = window.setTimeout(() => setCooldown((c) => Math.max(0, c - 1)), 1000);
    return () => window.clearTimeout(id);
  }, [step, cooldown]);

  const handleSendOtp = async () => {
    setErrorMsg('');
    setInfoMsg('');
    if (!email) {
      setErrorMsg('Registered email could not be loaded.');
      return;
    }
    setIsLoading(true);
    try {
      const res = await requestPasswordOtp(email, 'password_change');
      if (res.ok) {
        setStep(1);
        setOtp('');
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

  const handleVerify = async () => {
    setErrorMsg('');
    setInfoMsg('');
    if (!/^\d{6}$/.test(otp)) {
      setErrorMsg('Enter the 6-digit OTP.');
      return;
    }
    setIsLoading(true);
    try {
      const res = await verifyPasswordOtp(email, otp, 'password_change');
      if (res.ok) {
        setStep(2);
        setInfoMsg('OTP verified. Enter your new password.');
      } else {
        setErrorMsg(res.message);
      }
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    } finally {
      setIsLoading(false);
    }
  };

  const handleUpdate = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg('');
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
        purpose: 'password_change',
      });
      if (res.ok) {
        showToast('Password updated successfully!', 'success');
        navigate('/settings');
      } else {
        setErrorMsg(res.message);
      }
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <div className="mx-auto max-w-lg space-y-6">
      <Link to="/settings" className="inline-flex items-center gap-1.5 text-sm font-semibold text-primary hover:underline">
        <ArrowLeft className="h-4 w-4" /> Back to Settings
      </Link>

      <div className="card p-6 sm:p-8">
        <h1 className="text-xl font-extrabold text-app-fg">Change Password</h1>
        <p className="mt-1 text-sm text-app-muted">
          {step === 0
            ? 'We will send a 6-digit OTP to your registered email address.'
            : step === 1
            ? `Enter the 6-digit OTP sent to ${email}.`
            : 'Create and confirm your new password.'}
        </p>

        <form
          onSubmit={(e) => {
            e.preventDefault();
            if (step === 0) handleSendOtp();
            else if (step === 1) handleVerify();
            else handleUpdate(e);
          }}
          className="mt-6 space-y-4"
        >
          <div>
            <label className="mb-1 block text-xs font-semibold text-app-muted">Registered Email</label>
            <input type="email" value={email} disabled className="input-field" />
          </div>

          {step >= 1 && (
            <div>
              <label className="mb-1 block text-xs font-semibold text-app-muted">6-Digit OTP</label>
              <input
                type="text"
                inputMode="numeric"
                value={otp}
                disabled={step !== 1 || isLoading}
                onChange={(e) => setOtp(e.target.value.replace(/\D/g, '').slice(0, 6))}
                placeholder="000000"
                className="input-field text-center text-lg font-bold tracking-[0.35em]"
              />
            </div>
          )}

          {step === 2 && (
            <>
              <div>
                <label className="mb-1 block text-xs font-semibold text-app-muted">New Password</label>
                <div className="relative">
                  <input
                    type={showPassword ? 'text' : 'password'}
                    value={newPassword}
                    onChange={(e) => setNewPassword(e.target.value)}
                    placeholder="At least 6 characters"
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
                <label className="mb-1 block text-xs font-semibold text-app-muted">Confirm Password</label>
                <input
                  type={showPassword ? 'text' : 'password'}
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  placeholder="Re-enter new password"
                  className="input-field"
                />
              </div>
            </>
          )}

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
            {isLoading && <Loader2 className="h-4 w-4 animate-spin" />}
            {step === 0 ? 'Send OTP' : step === 1 ? 'Verify OTP' : 'Update Password'}
          </button>

          {step === 1 && (
            <div className="text-center">
              <button
                type="button"
                disabled={isLoading || cooldown > 0}
                onClick={handleSendOtp}
                className="text-sm font-semibold text-primary disabled:opacity-50"
              >
                {cooldown > 0 ? `Resend OTP in ${cooldown}s` : 'Resend OTP'}
              </button>
            </div>
          )}
        </form>
      </div>
    </div>
  );
};
