import { z } from 'zod';
import { parseCommaSeparatedTags } from './userSchemas';

export const SKILL_LEVEL_OPTIONS = [
  { value: 'BEGINNER', label: 'Beginner (4–6 credits/hr)' },
  { value: 'INTERMEDIATE', label: 'Intermediate (5–8 credits/hr)' },
  { value: 'ADVANCED', label: 'Advanced (6–10 credits/hr)' },
];

export const DELIVERY_MODE_OPTIONS = [
  { value: 'ONLINE', label: 'Online (Video)' },
  { value: 'CAMPUS', label: 'On-Campus' },
  { value: 'BOTH', label: 'Online & Campus' },
];

export const NEED_URGENCY_OPTIONS = [
  { value: 'LOW', label: 'Low' },
  { value: 'MEDIUM', label: 'Medium' },
  { value: 'HIGH', label: 'High (Urgent)' },
];

export const PROOF_TYPE_OPTIONS = [
  { value: 'LINK', label: 'Web / GitHub Link' },
  { value: 'PROJECT', label: 'Project Repo' },
  { value: 'FILE', label: 'Uploaded Document' },
  { value: 'CERTIFICATE', label: 'Certificate File' },
];

export const SESSION_LENGTH_CHOICES = [30, 45, 60, 90] as const;
const ALLOWED_DURATION_SET = new Set<number>(SESSION_LENGTH_CHOICES);

export const RATE_BANDS: Record<'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED', { min: number; max: number }> = {
  BEGINNER: { min: 4, max: 6 },
  INTERMEDIATE: { min: 5, max: 8 },
  ADVANCED: { min: 6, max: 10 },
};

export const skillOfferFormSchema = z
  .object({
    skillId: z.coerce.number().int().positive('Select a skill from the catalog'),
    title: z
      .string()
      .trim()
      .min(5, 'Title must be at least 5 characters')
      .max(80, 'Title must not exceed 80 characters'),
    description: z
      .string()
      .trim()
      .min(20, 'Description must be at least 20 characters')
      .max(2000, 'Description must not exceed 2000 characters'),
    level: z.enum(['BEGINNER', 'INTERMEDIATE', 'ADVANCED']),
    mode: z.enum(['ONLINE', 'CAMPUS', 'BOTH']),
    creditRatePerHour: z.coerce.number().min(4, 'Minimum 4 credits/hr').max(10, 'Maximum 10 credits/hr'),
    sessionLengthOptions: z
      .array(z.coerce.number().int())
      .min(1, 'Select at least one session length')
      .max(4)
      .refine(
        (vals) => vals.every((v) => ALLOWED_DURATION_SET.has(v)),
        'Session lengths must be chosen from 30, 45, 60, or 90 minutes',
      ),
    tagsText: z
      .string()
      .trim()
      .refine(
        (v) => parseCommaSeparatedTags(v).length <= 10 && parseCommaSeparatedTags(v).every((t) => t.length <= 50),
        'Maximum 10 tags, each up to 50 characters',
      )
      .optional(),
  })
  .refine(
    (data) => {
      const band = RATE_BANDS[data.level];
      return data.creditRatePerHour >= band.min && data.creditRatePerHour <= band.max;
    },
    {
      message: 'Credit rate must stay inside the allowed band for the chosen level',
      path: ['creditRatePerHour'],
    },
  );

export const learningNeedFormSchema = z.object({
  skillId: z.coerce.number().int().positive('Select the skill you want to learn'),
  title: z
    .string()
    .trim()
    .min(5, 'Title must be at least 5 characters')
    .max(100, 'Title must not exceed 100 characters'),
  description: z
    .string()
    .trim()
    .min(15, 'Describe what help you need (at least 15 characters)')
    .max(2000, 'Description must not exceed 2000 characters'),
  desiredLevel: z.enum(['BEGINNER', 'INTERMEDIATE', 'ADVANCED']),
  urgency: z.enum(['LOW', 'MEDIUM', 'HIGH']),
  budgetCredits: z.coerce.number().min(4, 'Minimum 4 credits').max(20, 'Maximum 20 credits'),
  bountyOpen: z.boolean(),
});

export const commentFormSchema = z.object({
  content: z
    .string()
    .trim()
    .min(2, 'Comment must be at least 2 characters')
    .max(1000, 'Comment must not exceed 1000 characters'),
  parentCommentId: z.number().int().positive().optional(),
});

export const skillProofFormSchema = z.object({
  type: z.enum(['LINK', 'FILE', 'CERTIFICATE', 'PROJECT']),
  urlOrFileId: z.string().trim().min(1, 'Provide a link or upload a file').max(500),
  description: z.string().trim().max(300).optional(),
});

export const verificationDecisionFormSchema = z.object({
  outcome: z.enum(['VERIFIED', 'NEEDS_EVIDENCE', 'REJECTED']),
  level: z.enum(['BEGINNER', 'INTERMEDIATE', 'ADVANCED']).optional(),
  remarks: z.string().trim().max(500).optional(),
});

export type SkillOfferFormValues = z.infer<typeof skillOfferFormSchema>;
export type LearningNeedFormValues = z.infer<typeof learningNeedFormSchema>;
export type CommentFormValues = z.infer<typeof commentFormSchema>;
export type SkillProofFormValues = z.infer<typeof skillProofFormSchema>;
export type VerificationDecisionFormValues = z.infer<typeof verificationDecisionFormSchema>;
