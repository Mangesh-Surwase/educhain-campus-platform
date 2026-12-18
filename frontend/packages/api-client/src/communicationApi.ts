import type { AxiosInstance } from 'axios';
import { unwrapApiResponse } from './client';
import type {
  ApiResponse,
  ChatMessageDto,
  ConversationDto,
  NotificationDto,
  NotificationPreferencesDto,
  PagedNotificationsResponse,
  ReadReceiptEvent,
  StartConversationPayload,
  UpdateNotificationPreferencesPayload,
} from './types';

export function createCommunicationApi(client: AxiosInstance) {
  return {
    listNotifications: async (
      params: { unreadOnly?: boolean; page?: number; size?: number } = {},
    ): Promise<PagedNotificationsResponse> => {
      const response = await client.get<ApiResponse<NotificationDto[]>>('/api/notifications', {
        params,
      });
      const items = unwrapApiResponse(response);
      return {
        items,
        meta: response.data.meta ?? {
          page: params.page ?? 0,
          size: params.size ?? 20,
          totalElements: items.length,
          totalPages: items.length > 0 ? 1 : 0,
        },
      };
    },

    getUnreadCount: async (): Promise<number> => {
      const data = unwrapApiResponse(
        await client.get<ApiResponse<{ unreadCount: number }>>('/api/notifications/unread-count'),
      );
      return data.unreadCount ?? 0;
    },

    markNotificationRead: async (id: string): Promise<NotificationDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<NotificationDto>>(`/api/notifications/${id}/read`),
      ),

    markAllNotificationsRead: async (): Promise<number> => {
      const data = unwrapApiResponse(
        await client.post<ApiResponse<{ markedRead: number }>>('/api/notifications/read-all'),
      );
      return data.markedRead ?? 0;
    },

    getPreferences: async (): Promise<NotificationPreferencesDto> =>
      unwrapApiResponse(
        await client.get<ApiResponse<NotificationPreferencesDto>>('/api/notifications/preferences'),
      ),

    updatePreferences: async (
      payload: UpdateNotificationPreferencesPayload,
    ): Promise<NotificationPreferencesDto> =>
      unwrapApiResponse(
        await client.put<ApiResponse<NotificationPreferencesDto>>(
          '/api/notifications/preferences',
          payload,
        ),
      ),

    listConversations: async (): Promise<ConversationDto[]> =>
      unwrapApiResponse(
        await client.get<ApiResponse<ConversationDto[]>>('/api/chat/conversations'),
      ),

    startConversation: async (payload: StartConversationPayload): Promise<ConversationDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<ConversationDto>>('/api/chat/conversations', payload),
      ),

    getMessages: async (
      conversationId: string,
      params: { before?: string; limit?: number } = {},
    ): Promise<ChatMessageDto[]> =>
      unwrapApiResponse(
        await client.get<ApiResponse<ChatMessageDto[]>>(
          `/api/chat/conversations/${conversationId}/messages`,
          { params },
        ),
      ),

    markConversationRead: async (conversationId: string): Promise<ReadReceiptEvent> =>
      unwrapApiResponse(
        await client.post<ApiResponse<ReadReceiptEvent>>(
          `/api/chat/conversations/${conversationId}/read`,
        ),
      ),
  };
}
