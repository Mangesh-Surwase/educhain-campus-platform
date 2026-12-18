import { z } from 'zod';

export const LEDGER_FILTER_OPTIONS = [
  { value: 'ALL', label: 'All Activity' },
  { value: 'WELCOME_BONUS', label: 'Welcome Bonus' },
  { value: 'TEACH_EARN', label: 'Teaching Earnings' },
  { value: 'QUALITY_BONUS', label: 'Quality & Verified Bonus' },
  { value: 'LEARN_SPEND', label: 'Learning Spend' },
  { value: 'ESCROW_HOLD', label: 'Escrow Holds' },
  { value: 'ESCROW_RELEASE', label: 'Escrow Releases' },
  { value: 'FACULTY_CREDIT_GRANT', label: 'Faculty Grants' },
  { value: 'REWARD_REDEEM', label: 'Reward Redemptions' },
  { value: 'PENALTY', label: 'Penalties' },
  { value: 'DECAY', label: 'Monthly Decay' },
  { value: 'ADMIN_ADJUST', label: 'Admin Adjustments' },
  { value: 'REFUND', label: 'Refunds' },
] as const;

export const REWARD_CATEGORY_OPTIONS = [
  { value: 'ALL', label: 'All Rewards' },
  { value: 'COLLEGE_CREDIT', label: 'College Credits' },
  { value: 'EVENT_PASS', label: 'Event Passes' },
  { value: 'CERTIFICATE', label: 'Certificates' },
  { value: 'PERK', label: 'Campus Perks' },
] as const;

export const GRANT_SOURCE_OPTIONS = [
  { value: 'SESSION_RATING_MILESTONE', label: 'Session Rating Milestone' },
  { value: 'BROADCAST_HOST', label: 'Broadcast Host' },
  { value: 'MENTOR_IMPACT', label: 'Mentor Impact' },
  { value: 'FACULTY_AWARD', label: 'Faculty Award' },
] as const;

export const creditDisputeSchema = z.object({
  sessionId: z.coerce.number().int().positive('Session ID must be a positive number'),
  reason: z
    .string()
    .trim()
    .min(10, 'Describe the settlement issue in at least 10 characters')
    .max(1000, 'Reason cannot exceed 1000 characters'),
});

export const adminCreditAdjustmentSchema = z.object({
  userId: z.coerce.number().int().positive('Target User ID is required'),
  amount: z.coerce
    .number()
    .refine((val) => val !== 0, 'Adjustment amount must be non-zero'),
  reason: z
    .string()
    .trim()
    .min(5, 'Audit reason must be at least 5 characters')
    .max(500, 'Reason cannot exceed 500 characters'),
});

export const createGrantSchema = z.object({
  userId: z.coerce.number().int().positive('Student or Mentor User ID is required'),
  sourceType: z.enum([
    'SESSION_RATING_MILESTONE',
    'BROADCAST_HOST',
    'MENTOR_IMPACT',
    'FACULTY_AWARD',
  ]),
  suggestedCredits: z.coerce.number().min(1, 'Minimum grant is 1.00 Cr').max(200),
  remarks: z.string().trim().max(500).optional(),
  autoApprove: z.boolean().default(false),
});

export const saveRewardCatalogSchema = z.object({
  title: z.string().trim().min(3, 'Title must be at least 3 characters').max(160),
  description: z.string().trim().min(5, 'Description must be at least 5 characters').max(500),
  category: z.enum(['COLLEGE_CREDIT', 'EVENT_PASS', 'CERTIFICATE', 'PERK']),
  creditCost: z.coerce.number().min(1, 'Cost must be at least 1 Cr'),
  stockRemaining: z.coerce.number().int().min(0, 'Stock cannot be negative'),
  active: z.boolean().default(true),
});

export type CreditDisputeFormValues = z.infer<typeof creditDisputeSchema>;
export type AdminCreditAdjustmentFormValues = z.infer<typeof adminCreditAdjustmentSchema>;
export type CreateGrantFormValues = z.infer<typeof createGrantSchema>;
export type SaveRewardCatalogFormValues = z.infer<typeof saveRewardCatalogSchema>;
