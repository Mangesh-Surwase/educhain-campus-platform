import type { AxiosInstance } from 'axios';
import { unwrapApiResponse } from './client';
import type {
  AddOfferMediaRequest,
  AddSkillProofRequest,
  ApiResponse,
  BountyStatus,
  CreateLearningNeedRequest,
  LearningNeedDto,
  NeedStatus,
  OfferStatus,
  PagedSkillCardsResponse,
  SaveSkillOfferRequest,
  SkillCardDto,
  SkillCategoryTreeDto,
  SkillCommentDto,
  SkillMediaDto,
  SkillOfferDetailDto,
  SkillOfferDto,
  SkillProofDto,
  SkillSearchParams,
  SuggestedTeacherDto,
  VerificationDecisionRequest,
  VerificationRequestDto,
} from './types';

export function createSkillApi(client: AxiosInstance) {
  return {
    getCategories: async (): Promise<SkillCategoryTreeDto[]> =>
      unwrapApiResponse(await client.get<ApiResponse<SkillCategoryTreeDto[]>>('/api/skills/categories')),

    searchOffers: async (params: SkillSearchParams = {}): Promise<PagedSkillCardsResponse> => {
      const response = await client.get<ApiResponse<SkillCardDto[]>>('/api/skills/offers', {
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

    getOfferDetail: async (id: number): Promise<SkillOfferDetailDto> =>
      unwrapApiResponse(await client.get<ApiResponse<SkillOfferDetailDto>>(`/api/skills/offers/${id}`)),

    getTrending: async (limit = 8): Promise<SkillCardDto[]> =>
      unwrapApiResponse(
        await client.get<ApiResponse<SkillCardDto[]>>('/api/skills/trending', {
          params: { limit },
        }),
      ),

    listMyOffers: async (): Promise<SkillOfferDto[]> =>
      unwrapApiResponse(await client.get<ApiResponse<SkillOfferDto[]>>('/api/skills/offers/me')),

    createOffer: async (payload: SaveSkillOfferRequest): Promise<SkillOfferDto> =>
      unwrapApiResponse(await client.post<ApiResponse<SkillOfferDto>>('/api/skills/offers', payload)),

    updateOffer: async (id: number, payload: SaveSkillOfferRequest): Promise<SkillOfferDto> =>
      unwrapApiResponse(await client.put<ApiResponse<SkillOfferDto>>(`/api/skills/offers/${id}`, payload)),

    updateOfferStatus: async (id: number, status: Extract<OfferStatus, 'ACTIVE' | 'PAUSED'>): Promise<SkillOfferDto> =>
      unwrapApiResponse(
        await client.patch<ApiResponse<SkillOfferDto>>(`/api/skills/offers/${id}/status`, { status }),
      ),

    deleteOffer: async (id: number): Promise<void> => {
      await client.delete(`/api/skills/offers/${id}`);
    },

    addOfferMedia: async (offerId: number, payload: AddOfferMediaRequest): Promise<SkillMediaDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<SkillMediaDto>>(`/api/skills/offers/${offerId}/media`, payload),
      ),

    deleteOfferMedia: async (offerId: number, mediaId: number): Promise<void> => {
      await client.delete(`/api/skills/offers/${offerId}/media/${mediaId}`);
    },

    likeOffer: async (offerId: number): Promise<{ likesCount: number }> =>
      unwrapApiResponse(
        await client.post<ApiResponse<{ likesCount: number }>>(`/api/skills/offers/${offerId}/like`),
      ),

    unlikeOffer: async (offerId: number): Promise<{ likesCount: number }> =>
      unwrapApiResponse(
        await client.delete<ApiResponse<{ likesCount: number }>>(`/api/skills/offers/${offerId}/like`),
      ),

    listComments: async (offerId: number): Promise<SkillCommentDto[]> =>
      unwrapApiResponse(
        await client.get<ApiResponse<SkillCommentDto[]>>(`/api/skills/offers/${offerId}/comments`),
      ),

    addComment: async (
      offerId: number,
      payload: { content: string; parentCommentId?: number },
    ): Promise<SkillCommentDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<SkillCommentDto>>(`/api/skills/offers/${offerId}/comments`, payload),
      ),

    deleteComment: async (offerId: number, commentId: number): Promise<void> => {
      await client.delete(`/api/skills/offers/${offerId}/comments/${commentId}`);
    },

    bookmarkOffer: async (offerId: number): Promise<void> => {
      await client.post(`/api/skills/offers/${offerId}/bookmark`);
    },

    removeBookmark: async (offerId: number): Promise<void> => {
      await client.delete(`/api/skills/offers/${offerId}/bookmark`);
    },

    listBookmarks: async (): Promise<SkillCardDto[]> =>
      unwrapApiResponse(await client.get<ApiResponse<SkillCardDto[]>>('/api/skills/bookmarks')),

    addProof: async (offerId: number, payload: AddSkillProofRequest): Promise<SkillProofDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<SkillProofDto>>(`/api/skills/offers/${offerId}/proofs`, payload),
      ),

    deleteProof: async (offerId: number, proofId: number): Promise<void> => {
      await client.delete(`/api/skills/offers/${offerId}/proofs/${proofId}`);
    },

    requestVerification: async (offerId: number): Promise<VerificationRequestDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<VerificationRequestDto>>(
          `/api/skills/offers/${offerId}/verification-requests`,
        ),
      ),

    listVerificationQueue: async (): Promise<VerificationRequestDto[]> =>
      unwrapApiResponse(
        await client.get<ApiResponse<VerificationRequestDto[]>>('/api/skills/verification-requests'),
      ),

    decideVerification: async (
      verificationId: number,
      payload: VerificationDecisionRequest,
    ): Promise<VerificationRequestDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<VerificationRequestDto>>(
          `/api/skills/verification-requests/${verificationId}/decision`,
          payload,
        ),
      ),

    listNeeds: async (params?: {
      skillId?: number;
      status?: NeedStatus;
      bountyStatus?: BountyStatus;
      onlyBounties?: boolean;
    }): Promise<LearningNeedDto[]> =>
      unwrapApiResponse(await client.get<ApiResponse<LearningNeedDto[]>>('/api/skills/needs', { params })),

    listMyNeeds: async (): Promise<LearningNeedDto[]> =>
      unwrapApiResponse(await client.get<ApiResponse<LearningNeedDto[]>>('/api/skills/needs/me')),

    createNeed: async (payload: CreateLearningNeedRequest): Promise<LearningNeedDto> =>
      unwrapApiResponse(await client.post<ApiResponse<LearningNeedDto>>('/api/skills/needs', payload)),

    updateNeedStatus: async (id: number, status: NeedStatus): Promise<LearningNeedDto> =>
      unwrapApiResponse(
        await client.patch<ApiResponse<LearningNeedDto>>(`/api/skills/needs/${id}/status`, { status }),
      ),

    deleteNeed: async (id: number): Promise<void> => {
      await client.delete(`/api/skills/needs/${id}`);
    },

    getSuggestedTeachers: async (needId: number): Promise<SuggestedTeacherDto[]> =>
      unwrapApiResponse(
        await client.get<ApiResponse<SuggestedTeacherDto[]>>(`/api/skills/needs/${needId}/suggestions`),
      ),
  };
}
