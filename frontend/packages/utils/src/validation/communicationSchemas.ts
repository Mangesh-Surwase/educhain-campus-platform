import { z } from 'zod';

const HH_MM_REGEX = /^([01]\d|2[0-3]):[0-5]\d$/;

export const notificationPreferencesSchema = z
  .object({
    emailEnabled: z.boolean(),
    inAppEnabled: z.boolean(),
    chatDigestEnabled: z.boolean(),
    quietHoursStart: z
      .string()
      .trim()
      .optional()
      .nullable()
      .refine((v) => !v || HH_MM_REGEX.test(v), 'Quiet hours start must use HH:mm (24h) format'),
    quietHoursEnd: z
      .string()
      .trim()
      .optional()
      .nullable()
      .refine((v) => !v || HH_MM_REGEX.test(v), 'Quiet hours end must use HH:mm (24h) format'),
  })
  .refine(
    (data) => {
      const hasStart = Boolean(data.quietHoursStart && data.quietHoursStart.trim());
      const hasEnd = Boolean(data.quietHoursEnd && data.quietHoursEnd.trim());
      return hasStart === hasEnd;
    },
    {
      message: 'Provide both quiet hours start and end times, or leave both blank',
      path: ['quietHoursEnd'],
    },
  );

export const chatMessageSchema = z.object({
  text: z
    .string()
    .trim()
    .min(1, 'Enter a message before sending')
    .max(2000, 'Message cannot exceed 2000 characters'),
});

export type NotificationPreferencesFormValues = z.infer<typeof notificationPreferencesSchema>;
export type ChatMessageFormValues = z.infer<typeof chatMessageSchema>;
