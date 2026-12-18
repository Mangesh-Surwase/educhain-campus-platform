import { describe, expect, it } from 'vitest';
import {
  counterProposeFormSchema,
  createExchangeRequestFormSchema,
  estimateExchangeCredits,
  parsePrepLinksInput,
  proposeSlotsFormSchema,
} from '../validation/exchangeSchemas';

describe('exchangeSchemas', () => {
  it('estimates credits accurately for LEARN and net-zero for SWAP', () => {
    expect(estimateExchangeCredits(8, 45, 'LEARN')).toBe(6);
    expect(estimateExchangeCredits(8, 30, 'LEARN')).toBe(4);
    expect(estimateExchangeCredits(8, 60, 'SWAP')).toBe(0);
  });

  it('validates exchange creation rules including SWAP offer requirement and prepLinks limit', () => {
    expect(
      createExchangeRequestFormSchema.safeParse({
        type: 'LEARN',
        estimatedMinutes: 60,
        message: 'Would love help structuring clean Spring Boot REST layers.',
        agenda: 'Review controllers and exception handling',
        prepLinksText: 'https://github.com/riya/demo-api',
      }).success,
    ).toBe(true);

    // SWAP without swapOfferId must fail
    expect(
      createExchangeRequestFormSchema.safeParse({
        type: 'SWAP',
        estimatedMinutes: 60,
        message: 'Happy to swap React basics for Spring Boot architecture.',
      }).success,
    ).toBe(false);

    // > 5 prepLinks must fail
    expect(
      createExchangeRequestFormSchema.safeParse({
        type: 'LEARN',
        estimatedMinutes: 30,
        message: 'Preparing for backend viva tomorrow evening.',
        prepLinksText: 'https://a.test, https://b.test, https://c.test, https://d.test, https://e.test, https://f.test',
      }).success,
    ).toBe(false);

    expect(parsePrepLinksInput(' https://a.test \n https://b.test ')).toEqual([
      'https://a.test',
      'https://b.test',
    ]);
  });

  it('validates counter-proposals and slot candidate time ranges', () => {
    expect(
      counterProposeFormSchema.safeParse({
        proposedMinutes: 90,
        note: 'Need 90 minutes for hands-on debugging',
      }).success,
    ).toBe(true);

    expect(
      counterProposeFormSchema.safeParse({
        proposedMinutes: 50,
      }).success,
    ).toBe(false);

    expect(
      proposeSlotsFormSchema.safeParse({
        slots: [
          {
            startAt: '2026-12-10T11:30:00Z',
            endAt: '2026-12-10T12:30:00Z',
            mode: 'ONLINE',
          },
        ],
      }).success,
    ).toBe(true);

    expect(
      proposeSlotsFormSchema.safeParse({
        slots: [
          {
            startAt: '2026-12-10T12:30:00Z',
            endAt: '2026-12-10T11:30:00Z',
          },
        ],
      }).success,
    ).toBe(false);
  });
});
