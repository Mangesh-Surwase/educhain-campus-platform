import type { AxiosInstance } from 'axios';
import { unwrapApiResponse } from './client';
import type {
  AdminLoginChallengeResponse,
  ApiResponse,
  AuthTokenResponse,
  RegistrationResponse,
  TotpConfirmResponse,
  TotpSetupResponse,
} from './types';

export interface RegisterPayload {
  fullName: string;
  email: string;
  password: string;
  prnNumber: string;
  departmentId: number;
  yearOfStudy: number;
  division: string;
}

export interface LoginPayload {
  email: string;
  password: string;
}

export function createAuthApi(client: AxiosInstance) {
  return {
    registerStudent: async (payload: RegisterPayload): Promise<RegistrationResponse> =>
      unwrapApiResponse(await client.post<ApiResponse<RegistrationResponse>>('/api/auth/student/register', payload)),

    registerMentor: async (payload: RegisterPayload): Promise<RegistrationResponse> =>
      unwrapApiResponse(await client.post<ApiResponse<RegistrationResponse>>('/api/auth/mentor/register', payload)),

    verifyOtp: async (payload: { email: string; code: string }): Promise<RegistrationResponse> =>
      unwrapApiResponse(await client.post<ApiResponse<RegistrationResponse>>('/api/auth/verify-otp', payload)),

    resendOtp: async (payload: { email: string }): Promise<RegistrationResponse> =>
      unwrapApiResponse(await client.post<ApiResponse<RegistrationResponse>>('/api/auth/resend-otp', payload)),

    loginStudent: async (payload: LoginPayload): Promise<AuthTokenResponse> =>
      unwrapApiResponse(await client.post<ApiResponse<AuthTokenResponse>>('/api/auth/student/login', payload)),

    loginMentor: async (payload: LoginPayload): Promise<AuthTokenResponse> =>
      unwrapApiResponse(await client.post<ApiResponse<AuthTokenResponse>>('/api/auth/mentor/login', payload)),

    loginAdminStep1: async (payload: LoginPayload): Promise<AdminLoginChallengeResponse> =>
      unwrapApiResponse(await client.post<ApiResponse<AdminLoginChallengeResponse>>('/api/auth/admin/login', payload)),

    verifyAdmin2fa: async (payload: { challengeId: string; code: string }): Promise<AuthTokenResponse> =>
      unwrapApiResponse(await client.post<ApiResponse<AuthTokenResponse>>('/api/auth/admin/login/2fa', payload)),

    refreshSession: async (): Promise<AuthTokenResponse> =>
      unwrapApiResponse(await client.post<ApiResponse<AuthTokenResponse>>('/api/auth/refresh')),

    logout: async (): Promise<void> => {
      await client.post('/api/auth/logout');
    },

    logoutAll: async (): Promise<void> => {
      await client.post('/api/auth/logout-all');
    },

    forgotPassword: async (payload: { email: string }): Promise<void> => {
      await client.post('/api/auth/forgot-password', payload);
    },

    resetPassword: async (payload: { token: string; newPassword: string }): Promise<void> => {
      await client.post('/api/auth/reset-password', payload);
    },

    changePassword: async (payload: { currentPassword: string; newPassword: string }): Promise<void> => {
      await client.post('/api/auth/change-password', payload);
    },

    setup2fa: async (): Promise<TotpSetupResponse> =>
      unwrapApiResponse(await client.post<ApiResponse<TotpSetupResponse>>('/api/auth/2fa/setup')),

    confirm2fa: async (payload: { code: string }): Promise<TotpConfirmResponse> =>
      unwrapApiResponse(await client.post<ApiResponse<TotpConfirmResponse>>('/api/auth/2fa/confirm', payload)),
  };
}
