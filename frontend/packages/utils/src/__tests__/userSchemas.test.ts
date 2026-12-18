import { describe, expect, it } from 'vitest';
import {
  achievementSchema,
  availabilitySlotSchema,
  onboardingFormSchema,
  parseCommaSeparatedTags,
} from '../validation/userSchemas';

describe('userSchemas', () => {
  it('parses comma-separated skills without duplicates', () => {
    expect(parseCommaSeparatedTags('Java, Spring Boot, java,  React  , ')).toEqual([
      'Java',
      'Spring Boot',
      'React',
    ]);
  });

  it('validates onboarding payload matching backend requirements', () => {
    const valid = onboardingFormSchema.safeParse({
      fullName: 'Riya Sharma',
      displayName: 'Riya S',
      prnNumber: 'PRN2026101',
      departmentId: 1,
      yearOfStudy: 2,
      division: 'A',
      bio: 'Computer Engineering sophomore passionate about Java microservices and peer learning.',
      skillsKnownText: 'Java, Spring Boot',
      skillsWantedText: 'React, Docker',
      languagesText: 'English, Hindi',
      githubUrl: 'https://github.com/riya-dev',
      linkedinUrl: 'https://linkedin.com/in/riya-dev',
      portfolioUrl: '',
    });
    expect(valid.success).toBe(true);

    const shortBio = onboardingFormSchema.safeParse({
      fullName: 'Riya Sharma',
      prnNumber: 'PRN2026101',
      departmentId: 1,
      yearOfStudy: 2,
      division: 'A',
      bio: 'Too short bio',
      skillsKnownText: 'Java',
      skillsWantedText: 'React',
    });
    expect(shortBio.success).toBe(false);
  });

  it('enforces 15-minute increments and end-after-start on availability slots', () => {
    expect(
      availabilitySlotSchema.safeParse({
        dayOfWeek: 1,
        startTime: '09:00',
        endTime: '11:30',
        mode: 'BOTH',
      }).success,
    ).toBe(true);

    expect(
      availabilitySlotSchema.safeParse({
        dayOfWeek: 1,
        startTime: '09:10',
        endTime: '11:30',
        mode: 'ONLINE',
      }).success,
    ).toBe(false);

    expect(
      availabilitySlotSchema.safeParse({
        dayOfWeek: 1,
        startTime: '11:00',
        endTime: '10:00',
        mode: 'CAMPUS',
      }).success,
    ).toBe(false);
  });

  it('validates achievement category and title length', () => {
    expect(
      achievementSchema.safeParse({
        title: 'Smart India Hackathon Winner',
        category: 'HACKATHON',
        issuer: 'AICTE',
        achievedDate: '2026-08-15',
      }).success,
    ).toBe(true);

    expect(
      achievementSchema.safeParse({
        title: 'Hi',
        category: 'HACKATHON',
      }).success,
    ).toBe(false);
  });
});
