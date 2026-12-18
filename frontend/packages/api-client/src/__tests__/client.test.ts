import { describe, expect, it, vi } from 'vitest';
import { createApiClient } from '../client';
import { EduChainApiError } from '../error';
import { createSkillApi } from '../skillApi';
import { createUserApi } from '../userApi';

describe('api-client', () => {
  it('attaches bearer token and refreshes once on 401 before retrying', async () => {
    let token: string | null = 'expired-jwt';
    const onRefreshed = vi.fn((session) => {
      token = session.accessToken;
    });
    const onUnauthorized = vi.fn();

    const client = createApiClient({
      baseURL: 'http://localhost:8080',
      getAccessToken: () => token,
      onTokenRefreshed: onRefreshed,
      onUnauthorized,
    });

    let callCount = 0;
    client.defaults.adapter = async (cfg) => {
      callCount += 1;
      if (cfg.url === '/api/auth/refresh') {
        return {
          status: 200,
          statusText: 'OK',
          headers: {},
          config: cfg,
          data: {
            success: true,
            data: {
              accessToken: 'fresh-jwt',
              expiresIn: 900,
              user: { id: 1, fullName: 'Riya', email: 'r@college.edu.in', primaryPortal: 'STUDENT', roles: ['STUDENT'], twoFactorEnabled: false },
            },
            timestamp: new Date().toISOString(),
          },
        };
      }
      if (callCount === 1) {
        const err = new Error('Unauthorized') as Error & { response?: unknown; config?: unknown };
        err.config = cfg;
        err.response = {
          status: 401,
          data: { success: false, error: { code: 'UNAUTHORIZED', message: 'Expired' } },
        };
        throw err;
      }
      return {
        status: 200,
        statusText: 'OK',
        headers: {},
        config: cfg,
        data: { success: true, data: { authHeader: cfg.headers?.Authorization }, timestamp: new Date().toISOString() },
      };
    };

    const res = await client.get('/api/users/me');
    expect(res.data.data.authHeader).toBe('Bearer fresh-jwt');
    expect(onRefreshed).toHaveBeenCalledTimes(1);
    expect(onUnauthorized).not.toHaveBeenCalled();
  });

  it('normalizes API error envelopes into EduChainApiError', () => {
    const err = EduChainApiError.fromAxiosError({
      response: {
        status: 403,
        data: {
          correlationId: 'corr-7',
          error: { code: 'WRONG_PORTAL', message: 'Wrong portal' },
        },
      },
    });
    expect(err.status).toBe(403);
    expect(err.code).toBe('WRONG_PORTAL');
    expect(err.correlationId).toBe('corr-7');
  });

  it('calls user-service endpoints including multipart upload with userApi', async () => {
    const client = createApiClient({
      baseURL: 'http://localhost:8080',
      getAccessToken: () => 'jwt-token',
      onTokenRefreshed: vi.fn(),
      onUnauthorized: vi.fn(),
    });

    const recorded: Array<{ url?: string; method?: string; isFormData: boolean; contentType?: unknown }> = [];
    client.defaults.adapter = async (cfg) => {
      recorded.push({
        url: cfg.url,
        method: cfg.method,
        isFormData: cfg.data instanceof FormData,
        contentType: cfg.headers?.['Content-Type'],
      });
      return {
        status: 200,
        statusText: 'OK',
        headers: {},
        config: cfg,
        data: {
          success: true,
          data: cfg.url?.includes('/files')
            ? { fileId: 'file-1', bucket: 'attachments', originalFilename: 'cert.pdf', mimeType: 'application/pdf', sizeBytes: 120, checksumSha256: 'abc' }
            : { userId: 10, fullName: 'Riya Sharma', onboardingCompleted: true, profileCompleteness: 95, skillsKnownSummary: ['Java'], skillsWantedSummary: ['React'], languages: ['English'], reliabilityScore: 5.0 },
          timestamp: new Date().toISOString(),
        },
      };
    };

    const userApi = createUserApi(client);
    const profile = await userApi.getMyProfile();
    expect(profile.userId).toBe(10);

    const file = new File(['hello'], 'cert.pdf', { type: 'application/pdf' });
    const uploaded = await userApi.uploadFile('attachments', file);
    expect(uploaded.fileId).toBe('file-1');
    expect(recorded[1].isFormData).toBe(true);
    expect(recorded[1].contentType).toBe('multipart/form-data');
  });

  it('calls skill-service marketplace endpoints via skillApi', async () => {
    const client = createApiClient({
      baseURL: 'http://localhost:8080',
      getAccessToken: () => 'jwt-token',
      onTokenRefreshed: vi.fn(),
      onUnauthorized: vi.fn(),
    });

    client.defaults.adapter = async (cfg) => {
      if (cfg.url === '/api/skills/offers') {
        return {
          status: 200,
          statusText: 'OK',
          headers: {},
          config: cfg,
          data: {
            success: true,
            data: [{ id: 12, title: 'Spring Boot Microservices', skillName: 'Spring Boot' }],
            meta: { page: 0, size: 20, totalElements: 1, totalPages: 1 },
            timestamp: new Date().toISOString(),
          },
        };
      }
      return {
        status: 200,
        statusText: 'OK',
        headers: {},
        config: cfg,
        data: { success: true, data: { likesCount: 4 }, timestamp: new Date().toISOString() },
      };
    };

    const skillApi = createSkillApi(client);
    const search = await skillApi.searchOffers({ q: 'Spring' });
    expect(search.items).toHaveLength(1);
    expect(search.meta.totalElements).toBe(1);

    const liked = await skillApi.likeOffer(12);
    expect(liked.likesCount).toBe(4);
  });
});
