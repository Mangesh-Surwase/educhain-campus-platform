import { z } from 'zod';

const COMMON_WEAK_PASSWORDS = new Set([
  'password123',
  'password1234',
  '1234567890',
  '12345678901',
  'qwerty12345',
  'admin12345',
  'educhain123',
  'letmein1234',
  'welcome1234',
]);

export const strongPasswordSchema = z
  .string()
  .min(10, 'Password must be at least 10 characters')
  .max(72, 'Password must not exceed 72 characters')
  .refine(
    (val) => !COMMON_WEAK_PASSWORDS.has(val.trim().toLowerCase()),
    'Password is too common; please choose a stronger passphrase',
  );

export const registrationSchema = z.object({
  fullName: z
    .string()
    .trim()
    .min(2, 'Full name must be at least 2 characters')
    .max(120, 'Full name must not exceed 120 characters'),
  email: z.string().trim().email('Enter a valid college email address').max(190),
  password: strongPasswordSchema,
  prnNumber: z
    .string()
    .trim()
    .min(4, 'PRN must be at least 4 characters')
    .max(40, 'PRN must not exceed 40 characters')
    .regex(/^[A-Za-z0-9_-]+$/, 'PRN may only contain letters, numbers, - or _'),
  departmentId: z.coerce.number().int().positive('Select your department'),
  yearOfStudy: z.coerce.number().int().min(1, 'Select academic year').max(5),
  division: z.string().trim().min(1, 'Division is required').max(10),
});

export const verifyOtpSchema = z.object({
  email: z.string().trim().email('Enter a valid college email address'),
  code: z
    .string()
    .trim()
    .regex(/^\d{6}$/, 'OTP must be exactly 6 digits'),
});

export const loginSchema = z.object({
  email: z.string().trim().email('Enter a valid college email address'),
  password: z.string().min(1, 'Password is required'),
});

export const admin2faSchema = z.object({
  challengeId: z.string().min(1),
  code: z
    .string()
    .trim()
    .regex(/^(\d{6}|[A-Za-z0-9]{8,12})$/, 'Enter a 6-digit authenticator code or recovery code'),
});

export const forgotPasswordSchema = z.object({
  email: z.string().trim().email('Enter a valid college email address'),
});

export const resetPasswordSchema = z.object({
  token: z.string().trim().min(1, 'Reset token is required'),
  newPassword: strongPasswordSchema,
});

export type RegistrationFormValues = z.infer<typeof registrationSchema>;
export type VerifyOtpFormValues = z.infer<typeof verifyOtpSchema>;
export type LoginFormValues = z.infer<typeof loginSchema>;
export type Admin2faFormValues = z.infer<typeof admin2faSchema>;
export type ForgotPasswordFormValues = z.infer<typeof forgotPasswordSchema>;
export type ResetPasswordFormValues = z.infer<typeof resetPasswordSchema>;
