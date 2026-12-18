import { z } from 'zod';

export const mentorApplicationSchema = z.object({
  type: z.enum(['SENIOR_STUDENT', 'ALUMNI', 'FACULTY', 'TA', 'CLUB_LEAD']),
  yearOrDesignation: z.string().trim().min(3, 'Enter your year or designation').max(120),
  expertiseAreas: z.array(z.string().trim().min(1)).min(1, 'Add at least one expertise area').max(12),
  achievements: z.string().trim().min(10, 'Describe key achievements (at least 10 characters)').max(2000),
  motivation: z.string().trim().min(15, 'Share your motivation to mentor (at least 15 characters)').max(2000),
});

export const createBroadcastSchema = z.object({
  title: z.string().trim().min(5, 'Enter a clear session title').max(200),
  topicCategory: z.enum(['PLACEMENT_EXPERIENCE', 'TECH_TALK', 'RESUME_CLINIC', 'WORKSHOP_QNA']),
  companyOrTag: z.string().trim().max(100).optional(),
  description: z.string().trim().min(15, 'Add a brief agenda or description').max(2000),
  scheduledStart: z.string().min(1, 'Select a start date & time'),
  durationMinutes: z.number().int().min(15).max(240),
  maxCapacity: z.number().int().min(5).max(500),
});

export const createOfficeHourSchema = z.object({
  weekday: z.string().trim().max(16).optional(),
  specificDate: z.string().optional(),
  startTime: z.string().min(1, 'Start time required'),
  endTime: z.string().min(1, 'End time required'),
  capacity: z.number().int().min(1).max(20),
  mode: z.enum(['ONLINE', 'CAMPUS', 'HYBRID']),
  topic: z.string().trim().min(3, 'Enter an office hour topic').max(200),
  recurring: z.boolean(),
});

export const createMentorshipRequestSchema = z.object({
  goalTitle: z.string().trim().min(4, 'Enter a mentorship goal title').max(160),
  goalDescription: z.string().trim().min(10, 'Describe what you want to achieve').max(1500),
  targetDate: z.string().optional(),
});
