import type { AxiosInstance } from 'axios';
import { unwrapApiResponse } from './client';
import type {
  AcceptExchangeRequestPayload,
  ApiResponse,
  BookingDto,
  CounterProposeRequestPayload,
  CreateExchangeRequestPayload,
  ExchangeListParams,
  ExchangeRequestDetailDto,
  ExchangeRequestDto,
  FreeSlotDto,
  PagedExchangeRequestsResponse,
  ProposeSlotsRequestPayload,
  ReasonRequestPayload,
  RescheduleBookingRequestPayload,
  SlotProposalDto,
} from './types';

export function createExchangeApi(client: AxiosInstance) {
  return {
    createRequest: async (payload: CreateExchangeRequestPayload): Promise<ExchangeRequestDto> =>
      unwrapApiResponse(await client.post<ApiResponse<ExchangeRequestDto>>('/api/exchanges', payload)),

    listRequests: async (params: ExchangeListParams = {}): Promise<PagedExchangeRequestsResponse> => {
      const response = await client.get<ApiResponse<ExchangeRequestDto[]>>('/api/exchanges', {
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

    getRequestDetail: async (id: number): Promise<ExchangeRequestDetailDto> =>
      unwrapApiResponse(
        await client.get<ApiResponse<ExchangeRequestDetailDto>>(`/api/exchanges/${id}`),
      ),

    acceptRequest: async (
      id: number,
      payload: AcceptExchangeRequestPayload = {},
    ): Promise<ExchangeRequestDetailDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<ExchangeRequestDetailDto>>(`/api/exchanges/${id}/accept`, payload),
      ),

    declineRequest: async (
      id: number,
      payload: ReasonRequestPayload = {},
    ): Promise<ExchangeRequestDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<ExchangeRequestDto>>(`/api/exchanges/${id}/decline`, payload),
      ),

    counterPropose: async (
      id: number,
      payload: CounterProposeRequestPayload,
    ): Promise<ExchangeRequestDetailDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<ExchangeRequestDetailDto>>(`/api/exchanges/${id}/counter`, payload),
      ),

    cancelRequest: async (
      id: number,
      payload: ReasonRequestPayload = {},
    ): Promise<ExchangeRequestDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<ExchangeRequestDto>>(`/api/exchanges/${id}/cancel`, payload),
      ),

    getFreeSlots: async (params: {
      userId: number;
      from: string;
      to: string;
      durationMin?: number;
    }): Promise<FreeSlotDto[]> =>
      unwrapApiResponse(
        await client.get<ApiResponse<FreeSlotDto[]>>('/api/schedule/free-slots', { params }),
      ),

    proposeSlots: async (payload: ProposeSlotsRequestPayload): Promise<SlotProposalDto[]> =>
      unwrapApiResponse(
        await client.post<ApiResponse<SlotProposalDto[]>>('/api/schedule/proposals', payload),
      ),

    acceptSlotProposal: async (proposalId: number): Promise<BookingDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<BookingDto>>(`/api/schedule/proposals/${proposalId}/accept`),
      ),

    rescheduleBooking: async (
      bookingId: number,
      payload: RescheduleBookingRequestPayload,
    ): Promise<BookingDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<BookingDto>>(`/api/schedule/bookings/${bookingId}/reschedule`, payload),
      ),

    cancelBooking: async (
      bookingId: number,
      payload: ReasonRequestPayload = {},
    ): Promise<BookingDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<BookingDto>>(`/api/schedule/bookings/${bookingId}/cancel`, payload),
      ),

    listMyBookings: async (params?: { from?: string; to?: string }): Promise<BookingDto[]> =>
      unwrapApiResponse(
        await client.get<ApiResponse<BookingDto[]>>('/api/schedule/bookings/me', { params }),
      ),

    downloadBookingIcs: async (bookingId: number): Promise<Blob> => {
      const response = await client.get<Blob>(`/api/schedule/bookings/${bookingId}/ics`, {
        responseType: 'blob',
      });
      return response.data;
    },
  };
}
