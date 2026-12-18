import React, { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { EduChainApiError } from '@educhain/api-client';
import { Alert, Button, Input } from '@educhain/ui';
import { loginSchema, type LoginFormValues } from '@educhain/utils';
import { LogIn } from 'lucide-react';
import { useAuth } from '../AuthContext';
import { AuthLayout } from './AuthLayout';

export interface LoginPageProps {
  mode: 'student' | 'mentor';
  portalLabel: string;
}

export const LoginPage: React.FC<LoginPageProps> = ({ mode, portalLabel }) => {
  const { authApi, setSession, portalError } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [serverError, setServerError] = useState<string | null>(null);
  const state = location.state as { portalMismatch?: boolean } | null;

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<LoginFormValues>({
    resolver: zodResolver(loginSchema),
  });

  const onSubmit = async (values: LoginFormValues) => {
    setServerError(null);
    try {
      const session =
        mode === 'student'
          ? await authApi.loginStudent(values)
          : await authApi.loginMentor(values);
      setSession(session);
      navigate('/', { replace: true });
    } catch (err) {
      setServerError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  return (
    <AuthLayout
      portalMode={mode}
      portalLabel={portalLabel}
      title={mode === 'student' ? 'Student Sign In' : 'Mentor / Senior Sign In'}
      subtitle="Sign in with your verified campus credentials."
    >
      <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
        {(serverError || portalError || state?.portalMismatch) && (
          <Alert tone="error">
            {serverError ?? portalError ?? 'Your session does not match this portal.'}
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

        <Input
          label="Password"
          type="password"
          autoComplete="current-password"
          error={errors.password?.message}
          {...register('password')}
        />

        <Button type="submit" fullWidth loading={isSubmitting}>
          <LogIn className="h-4 w-4" aria-hidden="true" />
          Sign In
        </Button>

        <div className="flex flex-wrap items-center justify-between gap-2 pt-1 text-sm text-mist-dark dark:text-mist-light">
          <Link to="/forgot" className="hover:text-navy-900 hover:underline dark:hover:text-white">
            Forgot password?
          </Link>
          <div className="flex items-center gap-3">
            <Link to="/verify" className="hover:text-navy-900 hover:underline dark:hover:text-white">
              Verify OTP
            </Link>
            <Link
              to="/register"
              className="font-semibold text-terracotta-700 hover:underline dark:text-champagne"
            >
              Create account
            </Link>
          </div>
        </div>
      </form>
    </AuthLayout>
  );
};
