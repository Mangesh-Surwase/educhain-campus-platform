import type { AxiosInstance } from 'axios';
import { unwrapApiResponse } from './client';
import type {
  ActionItemDto,
  ActionItemStatus,
  ApiResponse,
  BroadcastCategory,
  BroadcastRegistrationDto,
  BroadcastSessionDto,
  BroadcastStatus,
  CheckInDto,
  CreateBroadcastPayload,
  CreateOfficeHourPayload,
  GoalDto,
  MentorApplicationDto,
  MentorImpactDto,
  MentorNoteDto,
  MentorProfileDto,
  MentorshipRequestDto,
  MentorshipSummaryDto,
  MentorshipWorkspaceDto,
  MilestoneDto,
  NoteType,
  MentorNoteVisibility,
  OfficeHourBookingDto,
  OfficeHourSlotDto,
  SubmitMentorApplicationPayload,
  UpdateMentorProfilePayload,
} from './types';

export function createMentorshipApi(client: AxiosInstance) {
  return {
    submitApplication: async (payload: SubmitMentorApplicationPayload): Promise<MentorApplicationDto> =>
      unwrapApiResponse(await client.post<ApiResponse<MentorApplicationDto>>('/api/mentorship/applications', payload)),

    getMyApplication: async (): Promise<MentorApplicationDto> =>
      unwrapApiResponse(await client.get<ApiResponse<MentorApplicationDto>>('/api/mentorship/applications/me')),

    browseMentors: async (params: {
      expertise?: string;
      acceptingMentees?: boolean;
      minRating?: number;
      q?: string;
    } = {}): Promise<MentorProfileDto[]> =>
      unwrapApiResponse(await client.get<ApiResponse<MentorProfileDto[]>>('/api/mentorship/mentors', { params })),

    getMentor: async (mentorId: number): Promise<MentorProfileDto> =>
      unwrapApiResponse(await client.get<ApiResponse<MentorProfileDto>>(`/api/mentorship/mentors/${mentorId}`)),

    updateMyProfile: async (payload: UpdateMentorProfilePayload): Promise<MentorProfileDto> =>
      unwrapApiResponse(await client.put<ApiResponse<MentorProfileDto>>('/api/mentorship/mentors/me/profile', payload)),

    getMyImpact: async (): Promise<MentorImpactDto> =>
      unwrapApiResponse(await client.get<ApiResponse<MentorImpactDto>>('/api/mentorship/mentors/me/impact')),

    createRequest: async (payload: {
      mentorId: number;
      goalTitle: string;
      goalDescription: string;
      targetDate?: string;
    }): Promise<MentorshipRequestDto> =>
      unwrapApiResponse(await client.post<ApiResponse<MentorshipRequestDto>>('/api/mentorship/requests', payload)),

    listIncomingRequests: async (): Promise<MentorshipRequestDto[]> =>
      unwrapApiResponse(await client.get<ApiResponse<MentorshipRequestDto[]>>('/api/mentorship/requests/incoming')),

    listOutgoingRequests: async (): Promise<MentorshipRequestDto[]> =>
      unwrapApiResponse(await client.get<ApiResponse<MentorshipRequestDto[]>>('/api/mentorship/requests/outgoing')),

    acceptRequest: async (id: number): Promise<MentorshipSummaryDto> =>
      unwrapApiResponse(await client.post<ApiResponse<MentorshipSummaryDto>>(`/api/mentorship/requests/${id}/accept`)),

    declineRequest: async (id: number, reason?: string): Promise<MentorshipRequestDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<MentorshipRequestDto>>(`/api/mentorship/requests/${id}/decline`, { reason }),
      ),

    listMyMentorships: async (): Promise<MentorshipSummaryDto[]> =>
      unwrapApiResponse(await client.get<ApiResponse<MentorshipSummaryDto[]>>('/api/mentorship/mentorships/me')),

    getWorkspace: async (id: number): Promise<MentorshipWorkspaceDto> =>
      unwrapApiResponse(await client.get<ApiResponse<MentorshipWorkspaceDto>>(`/api/mentorship/mentorships/${id}`)),

    addGoal: async (
      mentorshipId: number,
      payload: { title: string; description?: string; targetDate?: string },
    ): Promise<GoalDto> =>
      unwrapApiResponse(await client.post<ApiResponse<GoalDto>>(`/api/mentorship/mentorships/${mentorshipId}/goals`, payload)),

    addMilestone: async (
      mentorshipId: number,
      payload: { goalId: number; title: string; dueDate?: string },
    ): Promise<MilestoneDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<MilestoneDto>>(`/api/mentorship/mentorships/${mentorshipId}/milestones`, payload),
      ),

    completeMilestone: async (milestoneId: number): Promise<MilestoneDto> =>
      unwrapApiResponse(await client.patch<ApiResponse<MilestoneDto>>(`/api/mentorship/milestones/${milestoneId}/complete`)),

    addCheckIn: async (
      mentorshipId: number,
      payload: { weekNo: number; mood: number; progressText: string; blockers?: string; mentorFeedback?: string },
    ): Promise<CheckInDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<CheckInDto>>(`/api/mentorship/mentorships/${mentorshipId}/check-ins`, payload),
      ),

    addActionItem: async (
      mentorshipId: number,
      payload: { title: string; assignedTo?: number; dueDate?: string },
    ): Promise<ActionItemDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<ActionItemDto>>(`/api/mentorship/mentorships/${mentorshipId}/action-items`, payload),
      ),

    updateActionItemStatus: async (itemId: number, status: ActionItemStatus): Promise<ActionItemDto> =>
      unwrapApiResponse(
        await client.patch<ApiResponse<ActionItemDto>>(`/api/mentorship/action-items/${itemId}`, { status }),
      ),

    addNote: async (
      mentorshipId: number,
      payload: { content: string; visibility?: MentorNoteVisibility; noteType?: NoteType },
    ): Promise<MentorNoteDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<MentorNoteDto>>(`/api/mentorship/mentorships/${mentorshipId}/notes`, payload),
      ),

    completeMentorship: async (mentorshipId: number, outcomeSummary: string): Promise<MentorshipSummaryDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<MentorshipSummaryDto>>(`/api/mentorship/mentorships/${mentorshipId}/complete`, {
          outcomeSummary,
        }),
      ),

    createOfficeHour: async (payload: CreateOfficeHourPayload): Promise<OfficeHourSlotDto> =>
      unwrapApiResponse(await client.post<ApiResponse<OfficeHourSlotDto>>('/api/mentorship/office-hours', payload)),

    listOfficeHours: async (mentorId?: number): Promise<OfficeHourSlotDto[]> =>
      unwrapApiResponse(
        await client.get<ApiResponse<OfficeHourSlotDto[]>>('/api/mentorship/office-hours', {
          params: mentorId ? { mentorId } : undefined,
        }),
      ),

    deleteOfficeHour: async (id: number): Promise<void> => {
      await client.delete(`/api/mentorship/office-hours/${id}`);
    },

    bookOfficeHour: async (
      slotId: number,
      payload: { bookingDate?: string; topicNote?: string } = {},
    ): Promise<OfficeHourBookingDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<OfficeHourBookingDto>>(`/api/mentorship/office-hours/${slotId}/book`, payload),
      ),

    listMyOfficeHourBookings: async (): Promise<OfficeHourBookingDto[]> =>
      unwrapApiResponse(
        await client.get<ApiResponse<OfficeHourBookingDto[]>>('/api/mentorship/office-hours/bookings/me'),
      ),

    createBroadcast: async (payload: CreateBroadcastPayload): Promise<BroadcastSessionDto> =>
      unwrapApiResponse(await client.post<ApiResponse<BroadcastSessionDto>>('/api/mentorship/broadcasts', payload)),

    listBroadcasts: async (params: {
      topicCategory?: BroadcastCategory;
      status?: BroadcastStatus;
      q?: string;
    } = {}): Promise<BroadcastSessionDto[]> =>
      unwrapApiResponse(await client.get<ApiResponse<BroadcastSessionDto[]>>('/api/mentorship/broadcasts', { params })),

    getBroadcast: async (id: number): Promise<BroadcastSessionDto> =>
      unwrapApiResponse(await client.get<ApiResponse<BroadcastSessionDto>>(`/api/mentorship/broadcasts/${id}`)),

    registerBroadcast: async (id: number, questionPrompt?: string): Promise<BroadcastRegistrationDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<BroadcastRegistrationDto>>(`/api/mentorship/broadcasts/${id}/register`, {
          questionPrompt,
        }),
      ),

    unregisterBroadcast: async (id: number): Promise<void> => {
      await client.delete(`/api/mentorship/broadcasts/${id}/register`);
    },

    cancelBroadcast: async (id: number): Promise<BroadcastSessionDto> =>
      unwrapApiResponse(await client.post<ApiResponse<BroadcastSessionDto>>(`/api/mentorship/broadcasts/${id}/cancel`)),

    listBroadcastRegistrations: async (id: number): Promise<BroadcastRegistrationDto[]> =>
      unwrapApiResponse(
        await client.get<ApiResponse<BroadcastRegistrationDto[]>>(`/api/mentorship/broadcasts/${id}/registrations`),
      ),
  };
}
