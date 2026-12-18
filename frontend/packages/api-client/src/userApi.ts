import type { AxiosInstance } from 'axios';
import { unwrapApiResponse } from './client';
import type {
  AchievementDto,
  ApiResponse,
  AvailabilityExceptionDto,
  AvailabilityResponse,
  AvailabilitySlotDto,
  BlockedUserDto,
  CreateAchievementRequest,
  DepartmentDto,
  FileBucket,
  FileUploadResponse,
  NotificationPreferenceDto,
  OnboardingRequest,
  PresignedUrlResponse,
  PrivacySettingsDto,
  ProfileResponse,
  PublicProfileResponse,
  PublicTranscriptResponse,
  ShowcaseResponse,
  UpdateProfileRequest,
} from './types';

export function createUserApi(client: AxiosInstance) {
  return {
    getDepartments: async (): Promise<DepartmentDto[]> =>
      unwrapApiResponse(await client.get<ApiResponse<DepartmentDto[]>>('/api/departments')),

    getMyProfile: async (): Promise<ProfileResponse> =>
      unwrapApiResponse(await client.get<ApiResponse<ProfileResponse>>('/api/users/me')),

    completeOnboarding: async (payload: OnboardingRequest): Promise<ProfileResponse> =>
      unwrapApiResponse(await client.put<ApiResponse<ProfileResponse>>('/api/users/me/onboarding', payload)),

    updateMyProfile: async (payload: UpdateProfileRequest): Promise<ProfileResponse> =>
      unwrapApiResponse(await client.put<ApiResponse<ProfileResponse>>('/api/users/me', payload)),

    uploadAvatar: async (file: File): Promise<ProfileResponse> => {
      const formData = new FormData();
      formData.append('file', file);
      return unwrapApiResponse(
        await client.post<ApiResponse<ProfileResponse>>('/api/users/me/avatar', formData),
      );
    },

    getPublicProfile: async (id: number): Promise<PublicProfileResponse> =>
      unwrapApiResponse(await client.get<ApiResponse<PublicProfileResponse>>(`/api/users/${id}`)),

    getPrivacy: async (): Promise<PrivacySettingsDto> =>
      unwrapApiResponse(await client.get<ApiResponse<PrivacySettingsDto>>('/api/users/me/privacy')),

    updatePrivacy: async (payload: PrivacySettingsDto): Promise<PrivacySettingsDto> =>
      unwrapApiResponse(await client.put<ApiResponse<PrivacySettingsDto>>('/api/users/me/privacy', payload)),

    getNotificationPreferences: async (): Promise<NotificationPreferenceDto[]> =>
      unwrapApiResponse(
        await client.get<ApiResponse<NotificationPreferenceDto[]>>('/api/users/me/notification-preferences'),
      ),

    updateNotificationPreferences: async (
      payload: NotificationPreferenceDto[],
    ): Promise<NotificationPreferenceDto[]> =>
      unwrapApiResponse(
        await client.put<ApiResponse<NotificationPreferenceDto[]>>(
          '/api/users/me/notification-preferences',
          payload,
        ),
      ),

    listBlockedUsers: async (): Promise<BlockedUserDto[]> =>
      unwrapApiResponse(await client.get<ApiResponse<BlockedUserDto[]>>('/api/users/me/blocks')),

    blockUser: async (id: number): Promise<void> => {
      await client.post(`/api/users/${id}/block`);
    },

    unblockUser: async (id: number): Promise<void> => {
      await client.delete(`/api/users/${id}/block`);
    },

    getMyAvailability: async (): Promise<AvailabilityResponse> =>
      unwrapApiResponse(await client.get<ApiResponse<AvailabilityResponse>>('/api/users/me/availability')),

    replaceWeeklySlots: async (slots: AvailabilitySlotDto[]): Promise<AvailabilityResponse> =>
      unwrapApiResponse(await client.put<ApiResponse<AvailabilityResponse>>('/api/users/me/availability', slots)),

    addAvailabilityException: async (
      payload: AvailabilityExceptionDto,
    ): Promise<AvailabilityExceptionDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<AvailabilityExceptionDto>>('/api/users/me/availability/exceptions', payload),
      ),

    deleteAvailabilityException: async (id: number): Promise<void> => {
      await client.delete(`/api/users/me/availability/exceptions/${id}`);
    },

    uploadFile: async (bucket: FileBucket, file: File): Promise<FileUploadResponse> => {
      const formData = new FormData();
      formData.append('file', file);
      return unwrapApiResponse(
        await client.post<ApiResponse<FileUploadResponse>>('/api/files', formData, {
          params: { bucket },
        }),
      );
    },

    getFileUrl: async (fileId: string): Promise<PresignedUrlResponse> =>
      unwrapApiResponse(
        await client.get<ApiResponse<PresignedUrlResponse>>(`/api/files/${encodeURIComponent(fileId)}/url`),
      ),

    listMyAchievements: async (): Promise<AchievementDto[]> =>
      unwrapApiResponse(await client.get<ApiResponse<AchievementDto[]>>('/api/users/me/achievements')),

    addAchievement: async (payload: CreateAchievementRequest): Promise<AchievementDto> =>
      unwrapApiResponse(await client.post<ApiResponse<AchievementDto>>('/api/users/me/achievements', payload)),

    deleteAchievement: async (id: number): Promise<void> => {
      await client.delete(`/api/users/me/achievements/${id}`);
    },

    listUserAchievements: async (id: number): Promise<AchievementDto[]> =>
      unwrapApiResponse(await client.get<ApiResponse<AchievementDto[]>>(`/api/users/${id}/achievements`)),

    getShowcase: async (id: number): Promise<ShowcaseResponse> =>
      unwrapApiResponse(await client.get<ApiResponse<ShowcaseResponse>>(`/api/users/${id}/showcase`)),

    getPublicTranscript: async (slug: string): Promise<PublicTranscriptResponse> =>
      unwrapApiResponse(
        await client.get<ApiResponse<PublicTranscriptResponse>>(
          `/api/users/public/transcript/${encodeURIComponent(slug)}`,
        ),
      ),
  };
}
