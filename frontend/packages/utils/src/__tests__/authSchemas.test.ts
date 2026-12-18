import { describe, expect, it } from 'vitest';
import { registrationSchema, verifyOtpSchema } from '../validation/authSchemas';

describe('authSchemas', () => {
  it('accepts valid campus registration input', () => {
    const parsed = registrationSchema.safeParse({
      fullName: 'Riya Sharma',
      email: 'riya@college.edu.in',
      password: 'CampusStrongPassword#1',
      prnNumber: 'PRN2026_01',
      departmentId: 1,
      yearOfStudy: 2,
      division: 'A',
    });
    expect(parsed.success).toBe(true);
  });

  it('rejects weak password and invalid PRN', () => {
    const parsed = registrationSchema.safeParse({
      fullName: 'Riya Sharma',
      email: 'riya@college.edu.in',
      password: 'password123',
      prnNumber: 'PRN 123',
      departmentId: 1,
      yearOfStudy: 2,
      division: 'A',
    });
    expect(parsed.success).toBe(false);
  });

  it('validates 6-digit OTP', () => {
    expect(verifyOtpSchema.safeParse({ email: 'riya@college.edu.in', code: '123456' }).success).toBe(true);
    expect(verifyOtpSchema.safeParse({ email: 'riya@college.edu.in', code: '12ab56' }).success).toBe(false);
  });
});
