import { describe, expect, it } from 'vitest';
import {
  disputeSessionFormSchema,
  reviewFormSchema,
  safetyReportFormSchema,
  sessionNoteFormSchema,
} from '../validation/sessionSchemas';

describe('sessionSchemas', () => {
  it('validates urgent safety incident reports and disputes', () => {
    expect(
      safetyReportFormSchema.safeParse({
        category: 'HARASSMENT',
        severity: 'CRITICAL',
        description: 'Participant used abusive language during the live session.',
        endSessionImmediately: true,
      }).success,
    ).toBe(true);

    expect(
      safetyReportFormSchema.safeParse({
        category: 'SPAM',
        severity: 'HIGH',
        description: 'Short',
        endSessionImmediately: false,
      }).success,
    ).toBe(false);

    expect(
      disputeSessionFormSchema.safeParse({
        reason: 'Audio dropped completely for 20 minutes.',
      }).success,
    ).toBe(true);
  });

  it('validates session notes and 5-star reviews', () => {
    expect(
      sessionNoteFormSchema.safeParse({
        content: 'Reviewed REST validation annotations.',
        visibility: 'BOTH',
      }).success,
    ).toBe(true);

    expect(
      reviewFormSchema.safeParse({
        rating: 5,
        comment: 'Clear and practical session.',
        tags: ['Clear Explanations', 'Punctual'],
      }).success,
    ).toBe(true);

    expect(
      reviewFormSchema.safeParse({
        rating: 6,
      }).success,
    ).toBe(false);
  });
});
