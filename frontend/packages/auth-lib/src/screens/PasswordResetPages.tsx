import React, { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Link, useSearchParams } from 'react-router-dom';
import { EduChainApiError } from '@educhain/api-client';
import { Alert, Button, Input } from '@educhain/ui';
import {
  forgotPasswordSchema,
  resetPasswordSchema,
  type ForgotPasswordFormValues,
  type ResetPasswordFormValues,
} from '@educhain/utils';
import { KeyRound, Mail } from 'lucide-react';
import { useAuth } from '../AuthContext';
import { AuthLayout } from './AuthLayout';

export const ForgotPasswordPage: React.FC<{ portalLabel: string }> = ({ portalLabel }) => {
  const { authApi } = useAuth();
  const [sent, setSent] = useState(false);
  const [serverError, setServerError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<ForgotPasswordFormValues>({
    resolver: zodResolver(forgotPasswordSchema),
  });

  const onSubmit = async (values: ForgotPasswordFormValues) => {
    setServerError(null);
    try {
      await authApi.forgotPassword(values);
      setSent(true);
    } catch (err) {
      setServerError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  return (
    <AuthLayout
      portalLabel={portalLabel}
      title="Forgot Password"
      subtitle="Request a 15-minute password reset link."
    >
      <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
        {serverError && <Alert tone="error">{serverError}</Alert>}
        {sent && (
          <Alert tone="success">
            If an active account exists for that email, a reset link has been sent.
          </Alert>
        )}
        <Input
          label="College Email"
          type="email"
          autoComplete="email"
          placeholder="riya@college.edu.in"
          error={errors.email?.message}
          {...register('email')}
        />
        <Button type="submit" fullWidth loading={isSubmitting}>
          <Mail className="h-4 w-4" aria-hidden="true" />
          Send Reset Link
        </Button>
        <p className="text-center text-sm">
          <Link
            to="/login"
            className="font-medium text-terracotta-700 hover:underline dark:text-champagne"
          >
            Back to sign in
          </Link>
        </p>
      </form>
    </AuthLayout>
  );
};

export const ResetPasswordPage: React.FC<{ portalLabel: string }> = ({ portalLabel }) => {
  const { authApi } = useAuth();
  const [params] = useSearchParams();
  const [done, setDone] = useState(false);
  const [serverError, setServerError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<ResetPasswordFormValues>({
    resolver: zodResolver(resetPasswordSchema),
    defaultValues: { token: params.get('token') ?? '', newPassword: '' },
  });

  const onSubmit = async (values: ResetPasswordFormValues) => {
    setServerError(null);
    try {
      await authApi.resetPassword(values);
      setDone(true);
    } catch (err) {
      setServerError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  return (
    <AuthLayout
      portalLabel={portalLabel}
      title="Set New Password"
      subtitle="Enter your reset token and choose a new password (min 10 characters)."
    >
      <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
        {serverError && <Alert tone="error">{serverError}</Alert>}
        {done && (
          <Alert tone="success">
            Password updated.{' '}
            <Link to="/login" className="font-semibold underline">
              Sign in now
            </Link>
          </Alert>
        )}
        <Input
          label="Reset Token"
          mono
          error={errors.token?.message}
          {...register('token')}
        />
        <Input
          label="New Password"
          type="password"
          autoComplete="new-password"
          hint="Minimum 10 characters."
          error={errors.newPassword?.message}
          {...register('newPassword')}
        />
        <Button type="submit" fullWidth loading={isSubmitting}>
          <KeyRound className="h-4 w-4" aria-hidden="true" />
          Reset Password
        </Button>
      </form>
    </AuthLayout>
  );
};
