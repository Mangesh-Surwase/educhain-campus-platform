import { z } from 'zod';

export const ALLOWED_EXCHANGE_DURATIONS = [30, 45, 60, 90] as const;

export const EXCHANGE_DURATION_OPTIONS = [
  { value: 30, label: '30 min' },
  { value: 45, label: '45 min' },
  { value: 60, label: '60 min' },
  { value: 90, label: '90 min' },
] as const;

export function estimateExchangeCredits(
  creditRatePerHour: number,
  estimatedMinutes: number,
  type: 'LEARN' | 'SWAP' | 'MENTOR' = 'LEARN',
): number {
  if (type === 'SWAP') {
    return 0;
  }
  if (!Number.isFinite(creditRatePerHour) || creditRatePerHour <= 0 || estimatedMinutes <= 0) {
    return 0;
  }
  return Math.round(((creditRatePerHour * estimatedMinutes) / 60) * 100) / 100;
}

export function parsePrepLinksInput(raw?: string): string[] {
  if (!raw) {
    return [];
  }
  return raw
    .split(/[\n,]/)
    .map((entry) => entry.trim())
    .filter(Boolean);
}

export const createExchangeRequestFormSchema = z
  .object({
    type: z.enum(['LEARN', 'SWAP', 'MENTOR']),
    estimatedMinutes: z.coerce
      .number()
      .int()
      .refine((v) => (ALLOWED_EXCHANGE_DURATIONS as readonly number[]).includes(v), {
        message: 'Duration must be 30, 45, 60, or 90 minutes',
      }),
    message: z
      .string()
      .trim()
      .min(5, 'Message must be at least 5 characters')
      .max(500, 'Message must not exceed 500 characters'),
    swapOfferId: z.preprocess(
      (v) => (v === '' || v === null || v === undefined ? undefined : Number(v)),
      z.number().int().positive('Select one of your skill offers to swap').optional(),
    ),
    bountyNeedId: z.preprocess(
      (v) => (v === '' || v === null || v === undefined ? undefined : Number(v)),
      z.number().int().positive().optional(),
    ),
    agenda: z
      .string()
      .trim()
      .max(1000, 'Agenda must not exceed 1000 characters')
      .optional(),
    prepLinksText: z
      .string()
      .trim()
      .refine((v) => {
        const links = parsePrepLinksInput(v);
        return links.length <= 5 && links.every((link) => link.length <= 300);
      }, 'Maximum 5 prep links, each up to 300 characters')
      .optional(),
  })
  .refine((data) => data.type !== 'SWAP' || Boolean(data.swapOfferId), {
    message: 'Select one of your active skill offers for a Skill Swap',
    path: ['swapOfferId'],
  });

export const counterProposeFormSchema = z.object({
  proposedMinutes: z.coerce
    .number()
    .int()
    .refine((v) => (ALLOWED_EXCHANGE_DURATIONS as readonly number[]).includes(v), {
      message: 'Proposed duration must be 30, 45, 60, or 90 minutes',
    }),
  note: z.string().trim().max(500, 'Counter note must not exceed 500 characters').optional(),
});

export const reasonFormSchema = z.object({
  reason: z.string().trim().max(500, 'Reason must not exceed 500 characters').optional(),
});

export const slotCandidateSchema = z
  .object({
    startAt: z.string().min(1, 'Start timestamp is required'),
    endAt: z.string().min(1, 'End timestamp is required'),
    mode: z.enum(['ONLINE', 'CAMPUS', 'BOTH']).optional(),
  })
  .refine((slot) => new Date(slot.endAt).getTime() > new Date(slot.startAt).getTime(), {
    message: 'Slot end time must be after start time',
  });

export const proposeSlotsFormSchema = z.object({
  slots: z
    .array(slotCandidateSchema)
    .min(1, 'Select at least 1 meeting slot')
    .max(5, 'Maximum 5 slot proposals are allowed at once'),
});

export const rescheduleBookingFormSchema = z
  .object({
    startAt: z.string().min(1, 'Start time is required'),
    endAt: z.string().min(1, 'End time is required'),
    mode: z.enum(['ONLINE', 'CAMPUS', 'BOTH']).optional(),
    reason: z.string().trim().max(500, 'Reason must not exceed 500 characters').optional(),
  })
  .refine((data) => new Date(data.endAt).getTime() > new Date(data.startAt).getTime(), {
    message: 'End time must be after start time',
  });

export type CreateExchangeRequestFormValues = z.infer<typeof createExchangeRequestFormSchema>;
export type CounterProposeFormValues = z.infer<typeof counterProposeFormSchema>;
export type ReasonFormValues = z.infer<typeof reasonFormSchema>;
export type ProposeSlotsFormValues = z.infer<typeof proposeSlotsFormSchema>;
export type RescheduleBookingFormValues = z.infer<typeof rescheduleBookingFormSchema>;
