import axios, { type AxiosInstance, type InternalAxiosRequestConfig } from 'axios';
import { EduChainApiError } from './error';
import type { ApiResponse, AuthTokenResponse } from './types';

export interface ApiClientConfig {
  baseURL: string;
  getAccessToken: () => string | null;
  onTokenRefreshed: (session: AuthTokenResponse) => void;
  onUnauthorized: () => void;
}

interface RetriableRequestConfig extends InternalAxiosRequestConfig {
  _retry?: boolean;
}

const SKIP_REFRESH_PATHS = [
  '/api/auth/refresh',
  '/api/auth/student/login',
  '/api/auth/mentor/login',
  '/api/auth/admin/login',
  '/api/auth/admin/login/2fa',
];

export function createApiClient(config: ApiClientConfig): AxiosInstance {
  const instance = axios.create({
    baseURL: config.baseURL,
    withCredentials: true,
    headers: {
      'Content-Type': 'application/json',
      'X-API-Version': '1',
    },
  });

  let refreshPromise: Promise<AuthTokenResponse> | null = null;

  instance.interceptors.request.use((req) => {
    const token = config.getAccessToken();
    if (token && req.headers) {
      req.headers.Authorization = `Bearer ${token}`;
    }
    if (req.data instanceof FormData && req.headers) {
      // Ensure FormData is not serialized as JSON by Axios transformRequest; XHR resolveConfig clears it to add boundary
      if (typeof req.headers.set === 'function') {
        req.headers.set('Content-Type', 'multipart/form-data');
      } else {
        req.headers['Content-Type'] = 'multipart/form-data';
      }
    }
    return req;
  });

  instance.interceptors.response.use(
    (response) => response,
    async (error) => {
      const original = error?.config as RetriableRequestConfig | undefined;
      const status = error?.response?.status;
      const reqUrl = original?.url ?? '';

      if (
        status === 401 &&
        original &&
        !original._retry &&
        !SKIP_REFRESH_PATHS.some((path) => reqUrl.includes(path))
      ) {
        original._retry = true;
        try {
          if (!refreshPromise) {
            refreshPromise = instance
              .post<ApiResponse<AuthTokenResponse>>('/api/auth/refresh')
              .then((res) => {
                if (!res.data.success || !res.data.data) {
                  throw new EduChainApiError(401, 'UNAUTHORIZED', 'Session refresh failed');
                }
                config.onTokenRefreshed(res.data.data);
                return res.data.data;
              })
              .finally(() => {
                refreshPromise = null;
              });
          }
          const refreshed = await refreshPromise;
          if (original.headers) {
            original.headers.Authorization = `Bearer ${refreshed.accessToken}`;
          }
          return instance(original);
        } catch (refreshError) {
          config.onUnauthorized();
          return Promise.reject(EduChainApiError.fromAxiosError(refreshError));
        }
      }

      return Promise.reject(EduChainApiError.fromAxiosError(error));
    },
  );

  return instance;
}

export function unwrapApiResponse<T>(response: { data: ApiResponse<T> }): T {
  if (!response.data.success || response.data.data === undefined) {
    const err = response.data.error;
    throw new EduChainApiError(
      400,
      err?.code ?? 'INTERNAL_ERROR',
      err?.message ?? 'Unexpected response payload',
      err?.details ?? [],
      response.data.correlationId,
    );
  }
  return response.data.data;
}
