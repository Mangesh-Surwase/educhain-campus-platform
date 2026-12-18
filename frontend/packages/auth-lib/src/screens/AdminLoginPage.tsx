import React, { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { AnimatePresence, motion, useReducedMotion } from 'framer-motion';
import { Link, useNavigate } from 'react-router-dom';
import { EduChainApiError, type AdminLoginChallengeResponse } from '@educhain/api-client';
import { Alert, Button, Input } from '@educhain/ui';
import {
  admin2faSchema,
  loginSchema,
  type Admin2faFormValues,
  type LoginFormValues,
} from '@educhain/utils';
import { CheckCircle2, KeyRound, ShieldCheck } from 'lucide-react';
import { useAuth } from '../AuthContext';
import { AuthLayout } from './AuthLayout';

export const AdminLoginPage: React.FC<{ portalLabel?: string }> = ({
  portalLabel = 'Faculty Admin Portal',
}) => {
  const { authApi, setSession } = useAuth();
  const navigate = useNavigate();
  const prefersReducedMotion = useReducedMotion();
  const [challenge, setChallenge] = useState<AdminLoginChallengeResponse | null>(null);
  const [serverError, setServerError] = useState<string | null>(null);

  const step1Form = useForm<LoginFormValues>({
    resolver: zodResolver(loginSchema),
  });

  const step2Form = useForm<Admin2faFormValues>({
    resolver: zodResolver(admin2faSchema),
  });

  const handleStep1 = async (values: LoginFormValues) => {
    setServerError(null);
    try {
      const res = await authApi.loginAdminStep1(values);
      setChallenge(res);
      step2Form.setValue('challengeId', res.challengeId);
    } catch (err) {
      setServerError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  const handleStep2 = async (values: Admin2faFormValues) => {
    setServerError(null);
    try {
      const session = await authApi.verifyAdmin2fa(values);
      setSession(session);
      navigate('/', { replace: true });
    } catch (err) {
      setServerError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  return (
    <AuthLayout
      portalMode="admin"
      portalLabel={portalLabel}
      title={challenge ? 'Two-Factor Verification' : 'Faculty Admin Sign In'}
      subtitle={
        challenge
          ? 'Enter your 6-digit authenticator code to complete sign in.'
          : 'Restricted portal for assigned College Faculty Administrators.'
      }
    >
      {/* 2-Step TOTP Security Indicator */}
      <div
        aria-label="Admin authentication steps"
        className="mb-5 grid grid-cols-2 gap-2 rounded-xl border border-mist/25 bg-frost/45 p-2 text-xs dark:border-mist/20 dark:bg-dusk-950/60"
      >
        <div
          className={`flex items-center gap-2 rounded-lg px-2.5 py-1.5 font-medium ${
            !challenge
              ? 'bg-white text-navy-900 shadow-frost-sm dark:bg-navy-600 dark:text-white'
              : 'text-emerald-700 dark:text-emerald-300'
          }`}
        >
          {challenge ? (
            <CheckCircle2 className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
          ) : (
            <KeyRound className="h-3.5 w-3.5 shrink-0 text-terracotta" aria-hidden="true" />
          )}
          <span>1. Credentials</span>
        </div>
        <div
          className={`flex items-center gap-2 rounded-lg px-2.5 py-1.5 font-medium ${
            challenge
              ? 'bg-white text-navy-900 shadow-frost-sm dark:bg-navy-600 dark:text-white'
              : 'text-mist-dark dark:text-mist-light'
          }`}
        >
          <ShieldCheck
            className={`h-3.5 w-3.5 shrink-0 ${challenge ? 'text-terracotta' : ''}`}
            aria-hidden="true"
          />
          <span>2. Authenticator Verification</span>
        </div>
      </div>

      {serverError && (
        <div className="mb-4">
          <Alert tone="error">{serverError}</Alert>
        </div>
      )}

      <AnimatePresence mode="wait">
        {!challenge ? (
          <motion.form
            key="admin-step-1"
            initial={prefersReducedMotion ? false : { opacity: 0, x: -8 }}
            animate={{ opacity: 1, x: 0 }}
            exit={prefersReducedMotion ? undefined : { opacity: 0, x: 8 }}
            transition={{ duration: 0.16 }}
            onSubmit={step1Form.handleSubmit(handleStep1)}
            className="space-y-4"
            noValidate
          >
            <Input
              label="Admin Email"
              type="email"
              autoComplete="email"
              placeholder="admin@college.edu.in"
              error={step1Form.formState.errors.email?.message}
              {...step1Form.register('email')}
            />
            <Input
              label="Password"
              type="password"
              autoComplete="current-password"
              error={step1Form.formState.errors.password?.message}
              {...step1Form.register('password')}
            />
            <Button type="submit" fullWidth loading={step1Form.formState.isSubmitting}>
              Continue to Verification
            </Button>
            <div className="flex items-center justify-between pt-1 text-xs text-mist-dark dark:text-mist-light">
              <span>Protected by two-step verification</span>
              <Link to="/forgot" className="hover:text-navy-900 hover:underline dark:hover:text-white">
                Forgot password?
              </Link>
            </div>
          </motion.form>
        ) : (
          <motion.form
            key="admin-step-2"
            initial={prefersReducedMotion ? false : { opacity: 0, x: 8 }}
            animate={{ opacity: 1, x: 0 }}
            exit={prefersReducedMotion ? undefined : { opacity: 0, x: -8 }}
            transition={{ duration: 0.16 }}
            onSubmit={step2Form.handleSubmit(handleStep2)}
            className="space-y-4"
            noValidate
          >
            {challenge.setupRequired && challenge.secret && (
              <Alert tone="warning" title="First-Time Authenticator Setup">
                <p className="mt-1">
                  Add this secret key to Google Authenticator / Authy and enter the generated
                  6-digit code:
                </p>
                <p className="mt-2 break-all rounded-lg border border-terracotta/30 bg-white px-2.5 py-1.5 font-mono text-xs text-navy-900 dark:bg-dusk-950 dark:text-champagne">
                  {challenge.secret}
                </p>
              </Alert>
            )}
            <input type="hidden" {...step2Form.register('challengeId')} />
            <Input
              label="Authenticator / Recovery Code"
              mono
              maxLength={12}
              autoComplete="one-time-code"
              placeholder="123456"
              error={step2Form.formState.errors.code?.message}
              {...step2Form.register('code')}
            />
            <Button type="submit" fullWidth loading={step2Form.formState.isSubmitting}>
              Verify & Enter Admin Portal
            </Button>
            <Button
              type="button"
              variant="ghost"
              fullWidth
              onClick={() => {
                setChallenge(null);
                setServerError(null);
              }}
            >
              Use different credentials
            </Button>
          </motion.form>
        )}
      </AnimatePresence>
    </AuthLayout>
  );
};
