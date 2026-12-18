import React, { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Link, useNavigate } from 'react-router-dom';
import { EduChainApiError } from '@educhain/api-client';
import { Alert, Badge, Button, Input, Select } from '@educhain/ui';
import {
  DEFAULT_DEPARTMENTS,
  registrationSchema,
  type RegistrationFormValues,
} from '@educhain/utils';
import { CheckCircle2, MailCheck } from 'lucide-react';
import { useAuth } from '../AuthContext';
import { AuthLayout } from './AuthLayout';

const YEAR_OPTIONS = [
  { value: 1, label: '1st Year (FE)' },
  { value: 2, label: '2nd Year (SE)' },
  { value: 3, label: '3rd Year (TE)' },
  { value: 4, label: '4th Year (BE)' },
  { value: 5, label: '5th Year / PG' },
];

export interface RegisterPageProps {
  mode: 'student' | 'mentor';
  portalLabel: string;
}

export const RegisterPage: React.FC<RegisterPageProps> = ({ mode, portalLabel }) => {
  const { authApi } = useAuth();
  const navigate = useNavigate();
  const [serverError, setServerError] = useState<string | null>(null);

  const {
    register,
    watch,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<RegistrationFormValues>({
    resolver: zodResolver(registrationSchema),
    defaultValues: {
      departmentId: 1,
      yearOfStudy: mode === 'mentor' ? 4 : 2,
      division: 'A',
    },
  });

  const watchedEmail = (watch('email') ?? '').trim().toLowerCase();
  const hasAcademicDomain =
    watchedEmail.includes('@') &&
    (watchedEmail.endsWith('.edu.in') ||
      watchedEmail.endsWith('.edu') ||
      watchedEmail.endsWith('.ac.in'));

  const onSubmit = async (values: RegistrationFormValues) => {
    setServerError(null);
    try {
      const response =
        mode === 'student'
          ? await authApi.registerStudent(values)
          : await authApi.registerMentor(values);
      navigate(`/verify?email=${encodeURIComponent(response.email)}`);
    } catch (err) {
      const apiErr = EduChainApiError.fromAxiosError(err);
      setServerError(apiErr.message);
    }
  };

  return (
    <AuthLayout
      portalMode={mode}
      portalLabel={portalLabel}
      title={mode === 'student' ? 'Create Student Account' : 'Create Senior / Mentor Account'}
      subtitle="Register with your official college email and PRN number."
    >
      <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
        {serverError && <Alert tone="error">{serverError}</Alert>}

        {mode === 'mentor' && (
          <div className="flex items-center justify-between rounded-xl border border-terracotta/30 bg-champagne/45 px-3.5 py-2 text-xs text-navy-900 dark:border-champagne/25 dark:bg-champagne/10 dark:text-champagne">
            <span>Senior / Mentor Track enables skill verification & webinars.</span>
            <Badge tone="terracotta">Senior</Badge>
          </div>
        )}

        <Input
          label="Full Name"
          autoComplete="name"
          placeholder="Riya Sharma"
          error={errors.fullName?.message}
          {...register('fullName')}
        />

        <div className="space-y-1">
          <Input
            label="College Email"
            type="email"
            autoComplete="email"
            placeholder="riya@college.edu.in"
            error={errors.email?.message}
            {...register('email')}
          />
          <div className="flex items-center gap-1.5 text-xs">
            {hasAcademicDomain ? (
              <span className="inline-flex items-center gap-1 font-medium text-emerald-700 dark:text-emerald-300">
                <CheckCircle2 className="h-3.5 w-3.5" aria-hidden="true" />
                Verified academic email pattern detected
              </span>
            ) : (
              <span className="inline-flex items-center gap-1 text-mist-dark dark:text-mist-light">
                <MailCheck className="h-3.5 w-3.5" aria-hidden="true" />
                Use your official college inbox (.edu / .edu.in / .ac.in)
              </span>
            )}
          </div>
        </div>

        <div className="grid grid-cols-2 gap-3">
          <Input
            label="PRN / Roll Number"
            mono
            placeholder="PRN2026101"
            hint="Letters, numbers, - or _"
            error={errors.prnNumber?.message}
            {...register('prnNumber')}
          />
          <Input
            label="Division"
            placeholder="A"
            error={errors.division?.message}
            {...register('division')}
          />
        </div>

        <div className="grid grid-cols-2 gap-3">
          <Select
            label="Department"
            options={DEFAULT_DEPARTMENTS.map((d) => ({
              value: d.id,
              label: `${d.code} – ${d.name}`,
            }))}
            error={errors.departmentId?.message}
            {...register('departmentId')}
          />
          <Select
            label="Academic Year"
            options={YEAR_OPTIONS}
            error={errors.yearOfStudy?.message}
            {...register('yearOfStudy')}
          />
        </div>

        <Input
          label="Password"
          type="password"
          autoComplete="new-password"
          hint="Minimum 10 characters; avoid common passphrases."
          error={errors.password?.message}
          {...register('password')}
        />

        <Button type="submit" fullWidth loading={isSubmitting}>
          Register & Send OTP
        </Button>

        <p className="text-center text-sm text-mist-dark dark:text-mist-light">
          Already verified?{' '}
          <Link
            to="/login"
            className="font-semibold text-terracotta-700 hover:underline dark:text-champagne"
          >
            Sign in
          </Link>
        </p>
      </form>
    </AuthLayout>
  );
};
