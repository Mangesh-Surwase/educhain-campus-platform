import { z } from 'zod';

export const SAFETY_CATEGORY_OPTIONS = [
  { value: 'HARASSMENT', label: 'Harassment or Bullying' },
  { value: 'INAPPROPRIATE_LANGUAGE', label: 'Inappropriate / Offensive Language' },
  { value: 'UNSAFE_BEHAVIOR', label: 'Unsafe / Threatening Behavior' },
  { value: 'SPAM', label: 'Spam or Commercial Solicitation' },
  { value: 'OTHER', label: 'Other Policy Violation' },
] as const;

export const SAFETY_SEVERITY_OPTIONS = [
  { value: 'HIGH', label: 'High (Urgent Faculty Review)' },
  { value: 'CRITICAL', label: 'Critical (End Room & Lock Immediately)' },
] as const;

export const REVIEW_TAG_PRESETS = [
  'Clear Explanations',
  'Punctual',
  'Hands-On Code',
  'Well-Prepared',
  'Patient & Supportive',
  'Practical Tips',
] as const;

export const sessionNoteFormSchema = z.object({
  content: z
    .string()
    .trim()
    .min(2, 'Note must be at least 2 characters')
    .max(2000, 'Note must not exceed 2000 characters'),
  visibility: z.enum(['BOTH', 'PRIVATE']),
});

export const disputeSessionFormSchema = z.object({
  reason: z
    .string()
    .trim()
    .min(5, 'Please provide at least 5 characters describing the issue')
    .max(1000, 'Reason must not exceed 1000 characters'),
});

export const safetyReportFormSchema = z.object({
  category: z.enum([
    'HARASSMENT',
    'INAPPROPRIATE_LANGUAGE',
    'UNSAFE_BEHAVIOR',
    'SPAM',
    'OTHER',
  ]),
  severity: z.enum(['HIGH', 'CRITICAL']),
  description: z
    .string()
    .trim()
    .min(10, 'Describe what occurred in at least 10 characters')
    .max(2000, 'Description must not exceed 2000 characters'),
  endSessionImmediately: z.boolean(),
});

export const reviewFormSchema = z.object({
  rating: z.coerce
    .number()
    .int()
    .min(1, 'Select a star rating from 1 to 5')
    .max(5, 'Rating cannot exceed 5 stars'),
  comment: z.string().trim().max(1000, 'Comment must not exceed 1000 characters').optional(),
  tags: z.array(z.string().trim().max(40)).max(6, 'Select up to 6 tags').optional(),
});

export type SessionNoteFormValues = z.infer<typeof sessionNoteFormSchema>;
export type DisputeSessionFormValues = z.infer<typeof disputeSessionFormSchema>;
export type SafetyReportFormValues = z.infer<typeof safetyReportFormSchema>;
export type ReviewFormValues = z.infer<typeof reviewFormSchema>;
