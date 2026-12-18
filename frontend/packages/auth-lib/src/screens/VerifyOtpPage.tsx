import React, { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Link, useSearchParams } from 'react-router-dom';
import { EduChainApiError } from '@educhain/api-client';
import { Alert, Button, Input } from '@educhain/ui';
import { verifyOtpSchema, type VerifyOtpFormValues } from '@educhain/utils';
import { Clock, ShieldCheck } from 'lucide-react';
import { useAuth } from '../AuthContext';
import { AuthLayout } from './AuthLayout';

export const VerifyOtpPage: React.FC<{ portalLabel: string }> = ({ portalLabel }) => {
  const { authApi } = useAuth();
  const [params] = useSearchParams();
  const initialEmail = params.get('email') ?? '';
  const [serverError, setServerError] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);
  const [cooldown, setCooldown] = useState<number>(0);
  const [otpFocused, setOtpFocused] = useState<boolean>(false);

  const {
    register,
    watch,
    handleSubmit,
    getValues,
    formState: { errors, isSubmitting },
  } = useForm<VerifyOtpFormValues>({
    resolver: zodResolver(verifyOtpSchema),
    defaultValues: { email: initialEmail, code: '' },
  });

  const otpValue = watch('code') ?? '';
  const codeField = register('code');

  useEffect(() => {
    if (cooldown <= 0) {
      return undefined;
    }
    const timer = setTimeout(() => setCooldown((c) => c - 1), 1000);
    return () => clearTimeout(timer);
  }, [cooldown]);

  const onSubmit = async (values: VerifyOtpFormValues) => {
    setServerError(null);
    setSuccessMsg(null);
    try {
      const res = await authApi.verifyOtp(values);
      setSuccessMsg(res.message);
    } catch (err) {
      setServerError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  const handleResend = async () => {
    const email = getValues('email').trim();
    if (!email) {
      setServerError('Enter your college email first.');
      return;
    }
    setServerError(null);
    try {
      const res = await authApi.resendOtp({ email });
      setSuccessMsg(res.message);
      setCooldown(60);
    } catch (err) {
      setServerError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  return (
    <AuthLayout
      portalLabel={portalLabel}
      title="Verify Campus Email"
      subtitle="Enter the 6-digit verification code sent to your college email inbox."
    >
      <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
        {serverError && <Alert tone="error">{serverError}</Alert>}
        {successMsg && (
          <Alert tone="success">
            {successMsg}{' '}
            <Link to="/login" className="font-semibold underline">
              Proceed to Login
            </Link>
          </Alert>
        )}

        <Input
          label="College Email"
          type="email"
          autoComplete="email"
          error={errors.email?.message}
          {...register('email')}
        />

        {/* Segmented 6-Digit Mono OTP Input */}
        <div className="space-y-1.5">
          <div className="flex items-center justify-between">
            <label
              htmlFor="verify-otp-code"
              className="block text-sm font-medium text-navy-700 dark:text-frost"
            >
              6-Digit OTP
            </label>
            <span className="font-mono text-[11px] text-mist-dark dark:text-mist-light">
              {otpValue.length}/6 digits
            </span>
          </div>

          <div className="relative">
            <div
              aria-hidden="true"
              className="grid grid-cols-6 gap-2"
            >
              {Array.from({ length: 6 }).map((_, idx) => {
                const char = otpValue[idx] ?? '';
                const isActiveSlot =
                  otpFocused &&
                  (idx === otpValue.length || (otpValue.length === 6 && idx === 5));
                return (
                  <div
                    key={idx}
                    className={`flex h-12 items-center justify-center rounded-xl border font-mono text-lg font-semibold transition ${
                      errors.code
                        ? 'border-red-500 bg-red-50/40 text-red-700 dark:bg-red-950/30 dark:text-red-300'
                        : isActiveSlot
                          ? 'border-terracotta bg-champagne/35 text-navy-900 ring-2 ring-terracotta/30 dark:bg-terracotta/15 dark:text-champagne'
                          : char
                            ? 'border-navy-600/50 bg-frost/45 text-navy-900 dark:border-frost/40 dark:bg-navy-700/60 dark:text-white'
                            : 'border-mist/45 bg-white/90 text-mist dark:border-mist/30 dark:bg-dusk-900/90'
                    }`}
                  >
                    {char || '•'}
                  </div>
                );
              })}
            </div>

            <input
              id="verify-otp-code"
              type="text"
              inputMode="numeric"
              autoComplete="one-time-code"
              maxLength={6}
              placeholder="123456"
              aria-invalid={Boolean(errors.code)}
              {...codeField}
              onFocus={() => setOtpFocused(true)}
              onBlur={(event) => {
                setOtpFocused(false);
                void codeField.onBlur(event);
              }}
              className="absolute inset-0 h-full w-full cursor-text opacity-0"
            />
          </div>

          {errors.code && (
            <p role="alert" className="text-xs font-medium text-red-600 dark:text-red-400">
              {errors.code.message}
            </p>
          )}
        </div>

        <Button type="submit" fullWidth loading={isSubmitting}>
          <ShieldCheck className="h-4 w-4" aria-hidden="true" />
          Verify Account
        </Button>

        <div className="flex flex-wrap items-center justify-between gap-2 pt-1 text-sm">
          <button
            type="button"
            disabled={cooldown > 0}
            onClick={handleResend}
            className="inline-flex items-center gap-1.5 rounded-full border border-mist/35 bg-frost/55 px-3 py-1 text-xs font-medium text-navy-700 transition hover:bg-frost disabled:cursor-not-allowed disabled:opacity-60 dark:border-mist/25 dark:bg-dusk-800 dark:text-frost"
          >
            <Clock className="h-3.5 w-3.5 text-terracotta" aria-hidden="true" />
            {cooldown > 0 ? `Resend OTP in ${cooldown}s` : 'Resend OTP'}
          </button>
          <Link
            to="/login"
            className="text-sm text-mist-dark hover:text-navy-900 hover:underline dark:text-mist-light dark:hover:text-white"
          >
            Back to login
          </Link>
        </div>
      </form>
    </AuthLayout>
  );
};
