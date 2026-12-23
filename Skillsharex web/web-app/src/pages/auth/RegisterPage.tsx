import React, { useEffect, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { Eye, EyeOff, Loader2 } from 'lucide-react';
import { registerUser, resendRegistrationOtp, verifyRegistrationOtp } from '../../api/auth';
import { extractErrorMessage } from '../../api/client';
import { useToast } from '../../context/ToastContext';
import { AuthShell } from './AuthShell';

export const RegisterPage: React.FC = () => {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const { showToast } = useToast();

  const initialVerifyEmail = searchParams.get('verify') || '';
  const [isOtpStep, setIsOtpStep] = useState(Boolean(initialVerifyEmail));
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState(initialVerifyEmail);
  const [phone, setPhone] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);

  const [otp, setOtp] = useState('');
  const [cooldown, setCooldown] = useState(0);
  const [isLoading, setIsLoading] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');
  const [infoMsg, setInfoMsg] = useState(
    initialVerifyEmail ? 'Enter the 6-digit OTP sent to your email or resend a new code.' : ''
  );

  useEffect(() => {
    if (!isOtpStep || cooldown <= 0) return;
    const id = window.setTimeout(() => setCooldown((c) => Math.max(0, c - 1)), 1000);
    return () => window.clearTimeout(id);
  }, [isOtpStep, cooldown]);

  const handleRegister = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg('');
    setInfoMsg('');

    const cleanName = fullName.trim();
    const cleanEmail = email.trim().toLowerCase();
    const cleanPhone = phone.trim();

    if (!cleanName || !cleanEmail || !cleanPhone || !password || !confirmPassword) {
      setErrorMsg('All fields are required.');
      return;
    }
    if (!/^[0-9]{10,15}$/.test(cleanPhone)) {
      setErrorMsg('Enter a valid phone number (10–15 digits).');
      return;
    }
    if (password.length < 6) {
      setErrorMsg('Password must be at least 6 characters.');
      return;
    }
    if (password !== confirmPassword) {
      setErrorMsg('Passwords do not match.');
      return;
    }

    setIsLoading(true);
    try {
      const res = await registerUser({
        full_name: cleanName,
        email: cleanEmail,
        phone: cleanPhone,
        password,
      });
      if (res.ok) {
        setEmail(cleanEmail);
        setIsOtpStep(true);
        setCooldown(Number(res.data?.resend_cooldown ?? 60));
        setInfoMsg(res.message || 'Verification OTP sent to your email.');
      } else {
        setErrorMsg(res.message);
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
      setErrorMsg('Please enter a valid 6-digit OTP.');
      return;
    }

    setIsLoading(true);
    try {
      const res = await verifyRegistrationOtp(email.trim().toLowerCase(), otp);
      if (res.ok) {
        showToast('Email verified! You can now log in.', 'success');
        navigate('/login', { replace: true });
      } else {
        setErrorMsg(res.message);
      }
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    } finally {
      setIsLoading(false);
    }
  };

  const handleResend = async () => {
    if (cooldown > 0) return;
    setErrorMsg('');
    setInfoMsg('');
    setIsLoading(true);
    try {
      const res = await resendRegistrationOtp(email.trim().toLowerCase());
      if (res.ok) {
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

  return (
    <AuthShell
      title={isOtpStep ? 'Verify Your Email' : 'Create Your Account'}
      subtitle={
        isOtpStep
          ? `Enter the 6-digit code sent to ${email}`
          : 'Join SkillShareX to learn and share skills for free'
      }
    >
      {!isOtpStep ? (
        <form onSubmit={handleRegister} className="space-y-4">
          <div>
            <label className="mb-1.5 block text-xs font-semibold text-app-muted">Full Name</label>
            <input
              type="text"
              value={fullName}
              onChange={(e) => setFullName(e.target.value)}
              placeholder="Your full name"
              disabled={isLoading}
              className="input-field"
            />
          </div>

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

          <div>
            <label className="mb-1.5 block text-xs font-semibold text-app-muted">Phone Number</label>
            <input
              type="tel"
              value={phone}
              onChange={(e) => setPhone(e.target.value.replace(/\D/g, '').slice(0, 15))}
              placeholder="10-digit mobile number"
              disabled={isLoading}
              className="input-field"
            />
          </div>

          <div>
            <label className="mb-1.5 block text-xs font-semibold text-app-muted">Password</label>
            <div className="relative">
              <input
                type={showPassword ? 'text' : 'password'}
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="At least 6 characters"
                disabled={isLoading}
                className="input-field pr-11"
              />
              <button
                type="button"
                onClick={() => setShowPassword((v) => !v)}
                className="absolute right-3 top-1/2 -translate-y-1/2 text-app-muted hover:text-app-fg"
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
              placeholder="Re-enter your password"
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
            {isLoading ? (
              <>
                <Loader2 className="h-4 w-4 animate-spin" />
                Sending OTP...
              </>
            ) : (
              'Create Account'
            )}
          </button>

          <p className="pt-2 text-center text-sm text-app-muted">
            Already have an account?{' '}
            <Link to="/login" className="font-semibold text-primary hover:underline">
              Login
            </Link>
          </p>
        </form>
      ) : (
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
            {isLoading ? (
              <>
                <Loader2 className="h-4 w-4 animate-spin" />
                Verifying...
              </>
            ) : (
              'Verify Email'
            )}
          </button>

          <div className="flex items-center justify-between pt-1 text-sm">
            <button
              type="button"
              onClick={() => setIsOtpStep(false)}
              className="text-app-muted hover:text-app-fg"
            >
              Change details
            </button>
            <button
              type="button"
              onClick={handleResend}
              disabled={isLoading || cooldown > 0}
              className="font-semibold text-primary disabled:opacity-50"
            >
              {cooldown > 0 ? `Resend OTP in ${cooldown}s` : 'Resend OTP'}
            </button>
          </div>
        </form>
      )}
    </AuthShell>
  );
};
