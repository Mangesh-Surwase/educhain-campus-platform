import type { AxiosInstance } from 'axios';
import { unwrapApiResponse } from './client';
import type {
  ApiResponse,
  DisputeSessionRequestPayload,
  JoinTokenResponse,
  SafetyIncidentDto,
  SafetyReportRequestPayload,
  SessionDetailDto,
  SessionDto,
  SessionNoteDto,
  SessionNoteRequestPayload,
  SessionStatus,
} from './types';

export function createSessionApi(client: AxiosInstance) {
  return {
    listMySessions: async (status?: SessionStatus): Promise<SessionDto[]> =>
      unwrapApiResponse(
        await client.get<ApiResponse<SessionDto[]>>('/api/sessions/me', {
          params: status ? { status } : undefined,
        }),
      ),

    getSessionDetail: async (id: number): Promise<SessionDetailDto> =>
      unwrapApiResponse(await client.get<ApiResponse<SessionDetailDto>>(`/api/sessions/${id}`)),

    getJoinToken: async (id: number): Promise<JoinTokenResponse> =>
      unwrapApiResponse(
        await client.get<ApiResponse<JoinTokenResponse>>(`/api/sessions/${id}/join-token`),
      ),

    sendHeartbeat: async (id: number): Promise<SessionDetailDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<SessionDetailDto>>(`/api/sessions/${id}/heartbeat`),
      ),

    leaveSession: async (id: number): Promise<SessionDetailDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<SessionDetailDto>>(`/api/sessions/${id}/leave`),
      ),

    confirmCompletion: async (id: number): Promise<SessionDetailDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<SessionDetailDto>>(`/api/sessions/${id}/confirm`),
      ),

    disputeSession: async (
      id: number,
      payload: DisputeSessionRequestPayload,
    ): Promise<SessionDetailDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<SessionDetailDto>>(`/api/sessions/${id}/dispute`, payload),
      ),

    listNotes: async (id: number): Promise<SessionNoteDto[]> =>
      unwrapApiResponse(
        await client.get<ApiResponse<SessionNoteDto[]>>(`/api/sessions/${id}/notes`),
      ),

    addNote: async (id: number, payload: SessionNoteRequestPayload): Promise<SessionNoteDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<SessionNoteDto>>(`/api/sessions/${id}/notes`, payload),
      ),

    reportSafetyIncident: async (
      id: number,
      payload: SafetyReportRequestPayload,
    ): Promise<SafetyIncidentDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<SafetyIncidentDto>>(
          `/api/sessions/${id}/safety-report`,
          payload,
        ),
      ),
  };
}
