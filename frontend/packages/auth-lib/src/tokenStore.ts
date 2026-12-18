import type { PortalAudience } from '@educhain/api-client';

export interface DecodedJwtClaims {
  sub?: string;
  aud?: string | string[];
  roles?: string[];
  email?: string;
  exp?: number;
}

/**
 * In-memory access token holder (never written to localStorage/sessionStorage per Section 13.1).
 */
export class InMemoryTokenStore {
  private accessToken: string | null = null;

  getToken(): string | null {
    return this.accessToken;
  }

  setToken(token: string | null): void {
    this.accessToken = token;
  }

  clear(): void {
    this.accessToken = null;
  }
}

export function decodeJwtClaims(token: string | null): DecodedJwtClaims | null {
  if (!token) {
    return null;
  }
  const parts = token.split('.');
  if (parts.length !== 3) {
    return null;
  }
  try {
    const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
    const padded = base64 + '='.repeat((4 - (base64.length % 4)) % 4);
    const json = atob(padded);
    return JSON.parse(json) as DecodedJwtClaims;
  } catch {
    return null;
  }
}

export function tokenMatchesPortal(token: string | null, expectedPortal: PortalAudience): boolean {
  const claims = decodeJwtClaims(token);
  if (!claims?.aud) {
    return false;
  }
  const audiences = Array.isArray(claims.aud) ? claims.aud : [claims.aud];
  return audiences.some((a) => a.toLowerCase() === expectedPortal.toLowerCase());
}
