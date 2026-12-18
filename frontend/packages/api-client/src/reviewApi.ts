import type { AxiosInstance } from 'axios';
import { unwrapApiResponse } from './client';
import type {
  ApiResponse,
  CreateReviewRequestPayload,
  PagedUserReviewsResponse,
  PendingReviewItemDto,
  ReviewDto,
  UpdateReviewRequestPayload,
  UserReviewsPageDto,
} from './types';

export function createReviewApi(client: AxiosInstance) {
  return {
    createReview: async (payload: CreateReviewRequestPayload): Promise<ReviewDto> =>
      unwrapApiResponse(await client.post<ApiResponse<ReviewDto>>('/api/reviews', payload)),

    updateReview: async (id: number, payload: UpdateReviewRequestPayload): Promise<ReviewDto> =>
      unwrapApiResponse(await client.put<ApiResponse<ReviewDto>>(`/api/reviews/${id}`, payload)),

    getUserReviews: async (
      userId: number,
      params: { page?: number; size?: number } = {},
    ): Promise<PagedUserReviewsResponse> => {
      const response = await client.get<ApiResponse<UserReviewsPageDto>>(
        `/api/reviews/users/${userId}`,
        { params },
      );
      const data = unwrapApiResponse(response);
      return {
        data,
        meta: response.data.meta ?? {
          page: params.page ?? 0,
          size: params.size ?? 10,
          totalElements: data.reviews.length,
          totalPages: data.reviews.length > 0 ? 1 : 0,
        },
      };
    },

    listPendingReviews: async (): Promise<PendingReviewItemDto[]> =>
      unwrapApiResponse(await client.get<ApiResponse<PendingReviewItemDto[]>>('/api/reviews/pending')),
  };
}
