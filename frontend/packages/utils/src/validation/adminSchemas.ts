import { z } from 'zod';

export const moderationActionSchema = z.object({
  actionType: z.enum(['DISMISS', 'WARN', 'HIDE_CONTENT', 'SUSPEND_1D', 'SUSPEND_7D', 'SUSPEND_30D', 'BAN']),
  note: z.string().trim().max(1000).optional(),
});

export const mentorDecisionSchema = z.object({
  approved: z.boolean(),
  reviewNote: z.string().trim().max(1000).optional(),
});

export const createAnnouncementSchema = z.object({
  title: z.string().trim().min(3, 'Enter a concise announcement title').max(200),
  message: z.string().trim().min(5, 'Enter the announcement message').max(3000),
  targetPortal: z.enum(['ALL', 'STUDENT', 'MENTOR']),
});
