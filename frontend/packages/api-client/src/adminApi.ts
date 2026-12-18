import type { AxiosInstance } from 'axios';
import { unwrapApiResponse } from './client';
import type {
  AdminReportDto,
  AnalyticsOverviewDto,
  AnalyticsTrendDto,
  AnnouncementDto,
  AnnouncementPortal,
  ApiResponse,
  AuditLogDto,
  MentorApplicationDto,
  MentorApplicationStatus,
  ModerationActionDto,
  ModerationActionType,
  ReportPriority,
  ReportStatus,
  ReportTargetType,
  UserModerationHistoryDto,
} from './types';

export function createAdminApi(client: AxiosInstance) {
  return {
    listReports: async (
      params: { priority?: ReportPriority; status?: ReportStatus; targetType?: ReportTargetType } = {},
    ): Promise<AdminReportDto[]> =>
      unwrapApiResponse(await client.get<ApiResponse<AdminReportDto[]>>('/api/admin/reports', { params })),

    getReport: async (id: number): Promise<AdminReportDto> =>
      unwrapApiResponse(await client.get<ApiResponse<AdminReportDto>>(`/api/admin/reports/${id}`)),

    applyReportAction: async (
      reportId: number,
      payload: { actionType: ModerationActionType; note?: string },
    ): Promise<ModerationActionDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<ModerationActionDto>>(`/api/admin/reports/${reportId}/action`, payload),
      ),

    listMentorApplications: async (status?: MentorApplicationStatus): Promise<MentorApplicationDto[]> =>
      unwrapApiResponse(
        await client.get<ApiResponse<MentorApplicationDto[]>>('/api/admin/mentors/applications', {
          params: status ? { status } : undefined,
        }),
      ),

    decideMentorApplication: async (
      id: number,
      payload: { approved: boolean; reviewNote?: string },
    ): Promise<MentorApplicationDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<MentorApplicationDto>>(`/api/admin/mentors/applications/${id}/decision`, payload),
      ),

    getUserModerationHistory: async (userId: number): Promise<UserModerationHistoryDto> =>
      unwrapApiResponse(
        await client.get<ApiResponse<UserModerationHistoryDto>>(`/api/admin/users/moderation-history/${userId}`),
      ),

    suspendUser: async (
      userId: number,
      payload: { days?: number; reason: string },
    ): Promise<ModerationActionDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<ModerationActionDto>>(`/api/admin/users/${userId}/suspend`, payload),
      ),

    unsuspendUser: async (userId: number, note?: string): Promise<ModerationActionDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<ModerationActionDto>>(`/api/admin/users/${userId}/unsuspend`, null, {
          params: note ? { note } : undefined,
        }),
      ),

    listAnnouncements: async (): Promise<AnnouncementDto[]> =>
      unwrapApiResponse(await client.get<ApiResponse<AnnouncementDto[]>>('/api/admin/announcements')),

    createAnnouncement: async (payload: {
      title: string;
      message: string;
      targetPortal?: AnnouncementPortal;
      expiresAt?: string;
    }): Promise<AnnouncementDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<AnnouncementDto>>('/api/admin/announcements', payload),
      ),

    deleteAnnouncement: async (id: number): Promise<void> => {
      await client.delete(`/api/admin/announcements/${id}`);
    },

    listAuditLogs: async (
      params: { actorId?: number; action?: string; entityType?: string } = {},
    ): Promise<AuditLogDto[]> =>
      unwrapApiResponse(await client.get<ApiResponse<AuditLogDto[]>>('/api/admin/audit-logs', { params })),

    getAnalyticsOverview: async (): Promise<AnalyticsOverviewDto> =>
      unwrapApiResponse(await client.get<ApiResponse<AnalyticsOverviewDto>>('/api/admin/analytics/overview')),

    getAnalyticsTrends: async (): Promise<AnalyticsTrendDto[]> =>
      unwrapApiResponse(await client.get<ApiResponse<AnalyticsTrendDto[]>>('/api/admin/analytics/trends')),
  };
}
