import { describe, expect, it } from 'vitest';
import {
  commentFormSchema,
  learningNeedFormSchema,
  skillOfferFormSchema,
  verificationDecisionFormSchema,
} from '../validation/skillSchemas';

describe('skillSchemas', () => {
  it('enforces level-based credit rate bands and duration choices on offers', () => {
    expect(
      skillOfferFormSchema.safeParse({
        skillId: 1,
        title: 'Java 21 & Clean OOP Foundations',
        description: 'Practical walkthrough of Java streams, collections, and clean OOP patterns.',
        level: 'BEGINNER',
        mode: 'ONLINE',
        creditRatePerHour: 5,
        sessionLengthOptions: [30, 60],
        tagsText: 'java, oop',
      }).success,
    ).toBe(true);

    // BEGINNER max is 6
    expect(
      skillOfferFormSchema.safeParse({
        skillId: 1,
        title: 'Java 21 & Clean OOP Foundations',
        description: 'Practical walkthrough of Java streams, collections, and clean OOP patterns.',
        level: 'BEGINNER',
        mode: 'ONLINE',
        creditRatePerHour: 9,
        sessionLengthOptions: [30],
      }).success,
    ).toBe(false);
  });

  it('validates urgent bounty learning needs, comments, and verification decisions', () => {
    expect(
      learningNeedFormSchema.safeParse({
        skillId: 1,
        title: 'Need DBMS BCNF revision',
        description: 'Preparing for tomorrow quiz and need normalization practice.',
        desiredLevel: 'INTERMEDIATE',
        urgency: 'HIGH',
        budgetCredits: 8,
        bountyOpen: true,
      }).success,
    ).toBe(true);

    expect(commentFormSchema.safeParse({ content: 'Hi' }).success).toBe(true);
    expect(commentFormSchema.safeParse({ content: 'x' }).success).toBe(false);

    expect(
      verificationDecisionFormSchema.safeParse({
        outcome: 'VERIFIED',
        level: 'ADVANCED',
        remarks: 'Approved certificate',
      }).success,
    ).toBe(true);
  });
});
