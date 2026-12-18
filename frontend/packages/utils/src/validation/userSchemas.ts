import { z } from 'zod';

export const ACADEMIC_YEAR_OPTIONS = [
  { value: 1, label: '1st Year (FE)' },
  { value: 2, label: '2nd Year (SE)' },
  { value: 3, label: '3rd Year (TE)' },
  { value: 4, label: '4th Year (BE)' },
  { value: 5, label: '5th Year / PG' },
];

export const DAY_OF_WEEK_OPTIONS = [
  { value: 1, label: 'Monday' },
  { value: 2, label: 'Tuesday' },
  { value: 3, label: 'Wednesday' },
  { value: 4, label: 'Thursday' },
  { value: 5, label: 'Friday' },
  { value: 6, label: 'Saturday' },
  { value: 7, label: 'Sunday' },
];

export const AVAILABILITY_MODE_OPTIONS = [
  { value: 'ONLINE', label: 'Online' },
  { value: 'CAMPUS', label: 'Campus' },
  { value: 'BOTH', label: 'Online & Campus' },
];

export const ACHIEVEMENT_CATEGORY_OPTIONS = [
  { value: 'HACKATHON', label: 'Hackathon' },
  { value: 'PLACEMENT', label: 'Placement' },
  { value: 'CERTIFICATION', label: 'Certification' },
  { value: 'COMPETITION', label: 'Competition' },
  { value: 'OTHER', label: 'Other' },
];

export function parseCommaSeparatedTags(input: string): string[] {
  const seen = new Set<string>();
  const result: string[] = [];
  for (const raw of input.split(',')) {
    const trimmed = raw.trim();
    if (!trimmed) {
      continue;
    }
    const key = trimmed.toLowerCase();
    if (!seen.has(key)) {
      seen.add(key);
      result.push(trimmed);
    }
  }
  return result;
}

export function formatTagsAsInput(tags?: string[] | null): string {
  return (tags ?? []).join(', ');
}

export function normalizeOptionalTime(value?: string | null): string {
  if (!value) {
    return '';
  }
  // Backend LocalTime serializes as HH:mm:ss; trim seconds for HTML time inputs
  return value.length >= 5 ? value.slice(0, 5) : value;
}

export function timeToMinutes(value: string): number {
  const [hoursStr, minutesStr] = value.split(':');
  const hours = Number(hoursStr);
  const minutes = Number(minutesStr);
  if (!Number.isInteger(hours) || !Number.isInteger(minutes)) {
    return Number.NaN;
  }
  return hours * 60 + minutes;
}

export function isFifteenMinuteStep(value: string): boolean {
  if (!/^\d{2}:\d{2}(:\d{2})?$/.test(value)) {
    return false;
  }
  const minutes = timeToMinutes(value);
  return !Number.isNaN(minutes) && minutes >= 0 && minutes < 24 * 60 && minutes % 15 === 0;
}

const optionalHttpUrlSchema = z
  .string()
  .trim()
  .max(255, 'URL must not exceed 255 characters')
  .regex(/^$|^https?:\/\/.*/, 'URL must start with http:// or https://')
  .optional();

const timeSlotFieldSchema = z
  .string()
  .trim()
  .regex(/^\d{2}:\d{2}(:\d{2})?$/, 'Enter time as HH:MM')
  .refine(isFifteenMinuteStep, 'Time must align to 15-minute intervals (e.g. 09:00, 09:15, 09:30)');

export const onboardingFormSchema = z.object({
  fullName: z.string().trim().min(2, 'Full name must be at least 2 characters').max(120),
  displayName: z.string().trim().max(80).optional(),
  prnNumber: z
    .string()
    .trim()
    .min(4, 'PRN must be at least 4 characters')
    .max(40, 'PRN must not exceed 40 characters')
    .regex(/^[A-Za-z0-9_-]+$/, 'PRN may only contain letters, numbers, - or _'),
  departmentId: z.coerce.number().int().positive('Select your department'),
  yearOfStudy: z.coerce.number().int().min(1, 'Select academic year').max(5),
  division: z.string().trim().min(1, 'Division is required').max(10),
  bio: z
    .string()
    .trim()
    .min(20, 'Bio must be at least 20 characters')
    .max(500, 'Bio must not exceed 500 characters'),
  skillsKnownText: z
    .string()
    .trim()
    .refine((v) => parseCommaSeparatedTags(v).length >= 1, 'Add at least one skill you know')
    .refine(
      (v) => parseCommaSeparatedTags(v).length <= 15 && parseCommaSeparatedTags(v).every((t) => t.length <= 60),
      'Maximum 15 skills, each up to 60 characters',
    ),
  skillsWantedText: z
    .string()
    .trim()
    .refine((v) => parseCommaSeparatedTags(v).length >= 1, 'Add at least one skill you want to learn')
    .refine(
      (v) => parseCommaSeparatedTags(v).length <= 15 && parseCommaSeparatedTags(v).every((t) => t.length <= 60),
      'Maximum 15 skills, each up to 60 characters',
    ),
  languagesText: z
    .string()
    .trim()
    .refine(
      (v) => parseCommaSeparatedTags(v).length <= 10 && parseCommaSeparatedTags(v).every((t) => t.length <= 40),
      'Maximum 10 languages, each up to 40 characters',
    )
    .optional(),
  linkedinUrl: optionalHttpUrlSchema,
  githubUrl: optionalHttpUrlSchema,
  portfolioUrl: optionalHttpUrlSchema,
});

export const profileUpdateFormSchema = z.object({
  fullName: z.string().trim().min(2, 'Full name must be at least 2 characters').max(120),
  displayName: z.string().trim().max(80).optional(),
  departmentId: z.coerce.number().int().positive('Select your department'),
  yearOfStudy: z.coerce.number().int().min(1, 'Select academic year').max(5),
  division: z.string().trim().min(1, 'Division is required').max(10),
  bio: z.string().trim().max(500, 'Bio must not exceed 500 characters').optional(),
  skillsKnownText: z
    .string()
    .trim()
    .refine(
      (v) => parseCommaSeparatedTags(v).length <= 15 && parseCommaSeparatedTags(v).every((t) => t.length <= 60),
      'Maximum 15 skills, each up to 60 characters',
    )
    .optional(),
  skillsWantedText: z
    .string()
    .trim()
    .refine(
      (v) => parseCommaSeparatedTags(v).length <= 15 && parseCommaSeparatedTags(v).every((t) => t.length <= 60),
      'Maximum 15 skills, each up to 60 characters',
    )
    .optional(),
  languagesText: z
    .string()
    .trim()
    .refine(
      (v) => parseCommaSeparatedTags(v).length <= 10 && parseCommaSeparatedTags(v).every((t) => t.length <= 40),
      'Maximum 10 languages, each up to 40 characters',
    )
    .optional(),
  timezone: z.string().trim().max(64).optional(),
  linkedinUrl: optionalHttpUrlSchema,
  githubUrl: optionalHttpUrlSchema,
  portfolioUrl: optionalHttpUrlSchema,
});

export const availabilitySlotSchema = z
  .object({
    dayOfWeek: z.coerce.number().int().min(1).max(7),
    startTime: timeSlotFieldSchema,
    endTime: timeSlotFieldSchema,
    mode: z.enum(['ONLINE', 'CAMPUS', 'BOTH']),
  })
  .refine((val) => timeToMinutes(val.endTime) > timeToMinutes(val.startTime), {
    message: 'End time must be after start time',
    path: ['endTime'],
  });

export const availabilityExceptionSchema = z
  .object({
    exceptionDate: z.string().regex(/^\d{4}-\d{2}-\d{2}$/, 'Select a valid date (YYYY-MM-DD)'),
    startTime: timeSlotFieldSchema,
    endTime: timeSlotFieldSchema,
    type: z.enum(['BLOCKED', 'EXTRA']),
  })
  .refine((val) => timeToMinutes(val.endTime) > timeToMinutes(val.startTime), {
    message: 'End time must be after start time',
    path: ['endTime'],
  });

export const achievementSchema = z.object({
  title: z.string().trim().min(3, 'Title must be at least 3 characters').max(140),
  category: z.enum(['HACKATHON', 'PLACEMENT', 'CERTIFICATION', 'COMPETITION', 'OTHER']),
  issuer: z.string().trim().max(120).optional(),
  achievedDate: z
    .string()
    .trim()
    .regex(/^$|^\d{4}-\d{2}-\d{2}$/, 'Use YYYY-MM-DD date format')
    .optional(),
  description: z.string().trim().max(500).optional(),
  proofFileId: z.string().trim().max(36).optional(),
});

export type OnboardingFormValues = z.infer<typeof onboardingFormSchema>;
export type ProfileUpdateFormValues = z.infer<typeof profileUpdateFormSchema>;
export type AvailabilitySlotFormValues = z.infer<typeof availabilitySlotSchema>;
export type AvailabilityExceptionFormValues = z.infer<typeof availabilityExceptionSchema>;
export type AchievementFormValues = z.infer<typeof achievementSchema>;
