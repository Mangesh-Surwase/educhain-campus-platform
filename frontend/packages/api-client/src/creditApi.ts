import type { AxiosInstance } from 'axios';
import { unwrapApiResponse } from './client';
import type {
  AdminCreditAdjustmentPayload,
  ApiResponse,
  CollegeCreditGrantDto,
  CreateCreditPolicyPayload,
  CreateDisputePayload,
  CreateGrantPayload,
  CreditDisputeDto,
  CreditEstimateDto,
  CreditPolicyDto,
  DisputeStatus,
  GrantDecisionPayload,
  GrantStatus,
  LeaderboardEntryDto,
  LeaderboardPeriod,
  LeaderboardScope,
  LedgerEntryDto,
  LedgerListParams,
  PagedLedgerResponse,
  RedemptionDecisionPayload,
  RedemptionStatus,
  ResolveDisputePayload,
  RewardCatalogItemDto,
  RewardRedemptionDto,
  SaveRewardCatalogPayload,
  WalletDto,
} from './types';

export function createCreditApi(client: AxiosInstance) {
  return {
    getWallet: async (): Promise<WalletDto> =>
      unwrapApiResponse(await client.get<ApiResponse<WalletDto>>('/api/credits/wallet')),

    getLedger: async (params: LedgerListParams = {}): Promise<PagedLedgerResponse> => {
      const response = await client.get<ApiResponse<LedgerEntryDto[]>>('/api/credits/ledger', {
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

    estimateCost: async (offerId: number, minutes = 60): Promise<CreditEstimateDto> =>
      unwrapApiResponse(
        await client.get<ApiResponse<CreditEstimateDto>>('/api/credits/estimate', {
          params: { offerId, minutes },
        }),
      ),

    listRewards: async (): Promise<RewardCatalogItemDto[]> =>
      unwrapApiResponse(
        await client.get<ApiResponse<RewardCatalogItemDto[]>>('/api/credits/rewards'),
      ),

    redeemReward: async (id: number): Promise<RewardRedemptionDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<RewardRedemptionDto>>(`/api/credits/rewards/${id}/redeem`),
      ),

    listMyRedemptions: async (): Promise<RewardRedemptionDto[]> =>
      unwrapApiResponse(
        await client.get<ApiResponse<RewardRedemptionDto[]>>('/api/credits/rewards/me'),
      ),

    openDispute: async (payload: CreateDisputePayload): Promise<CreditDisputeDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<CreditDisputeDto>>('/api/credits/disputes', payload),
      ),

    listMyDisputes: async (): Promise<CreditDisputeDto[]> =>
      unwrapApiResponse(
        await client.get<ApiResponse<CreditDisputeDto[]>>('/api/credits/disputes/me'),
      ),

    getLeaderboard: async (
      params: {
        scope?: LeaderboardScope;
        scopeId?: number;
        period?: LeaderboardPeriod;
        limit?: number;
      } = {},
    ): Promise<LeaderboardEntryDto[]> =>
      unwrapApiResponse(
        await client.get<ApiResponse<LeaderboardEntryDto[]>>('/api/credits/leaderboard', {
          params,
        }),
      ),

    // Faculty Admin Credit Governance
    listPolicies: async (): Promise<CreditPolicyDto[]> =>
      unwrapApiResponse(
        await client.get<ApiResponse<CreditPolicyDto[]>>('/api/admin/credits/policies'),
      ),

    createPolicy: async (payload: CreateCreditPolicyPayload): Promise<CreditPolicyDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<CreditPolicyDto>>('/api/admin/credits/policies', payload),
      ),

    adjustWallet: async (payload: AdminCreditAdjustmentPayload): Promise<WalletDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<WalletDto>>('/api/admin/credits/adjustments', payload),
      ),

    setWalletFrozen: async (userId: number, frozen: boolean): Promise<WalletDto> =>
      unwrapApiResponse(
        await client.patch<ApiResponse<WalletDto>>(
          `/api/admin/credits/wallets/${userId}/freeze`,
          null,
          { params: { frozen } },
        ),
      ),

    listGrants: async (status?: GrantStatus): Promise<CollegeCreditGrantDto[]> =>
      unwrapApiResponse(
        await client.get<ApiResponse<CollegeCreditGrantDto[]>>('/api/admin/credits/grants', {
          params: status ? { status } : undefined,
        }),
      ),

    createGrant: async (payload: CreateGrantPayload): Promise<CollegeCreditGrantDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<CollegeCreditGrantDto>>('/api/admin/credits/grants', payload),
      ),

    decideGrant: async (
      grantId: number,
      payload: GrantDecisionPayload,
    ): Promise<CollegeCreditGrantDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<CollegeCreditGrantDto>>(
          `/api/admin/credits/grants/${grantId}/decision`,
          payload,
        ),
      ),

    listAdminRewards: async (): Promise<RewardCatalogItemDto[]> =>
      unwrapApiResponse(
        await client.get<ApiResponse<RewardCatalogItemDto[]>>('/api/admin/credits/rewards'),
      ),

    createReward: async (payload: SaveRewardCatalogPayload): Promise<RewardCatalogItemDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<RewardCatalogItemDto>>('/api/admin/credits/rewards', payload),
      ),

    updateReward: async (
      rewardId: number,
      payload: SaveRewardCatalogPayload,
    ): Promise<RewardCatalogItemDto> =>
      unwrapApiResponse(
        await client.put<ApiResponse<RewardCatalogItemDto>>(
          `/api/admin/credits/rewards/${rewardId}`,
          payload,
        ),
      ),

    listAdminRedemptions: async (status?: RedemptionStatus): Promise<RewardRedemptionDto[]> =>
      unwrapApiResponse(
        await client.get<ApiResponse<RewardRedemptionDto[]>>('/api/admin/credits/redemptions', {
          params: status ? { status } : undefined,
        }),
      ),

    decideRedemption: async (
      redemptionId: number,
      payload: RedemptionDecisionPayload,
    ): Promise<RewardRedemptionDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<RewardRedemptionDto>>(
          `/api/admin/credits/redemptions/${redemptionId}/decision`,
          payload,
        ),
      ),

    listAdminDisputes: async (status?: DisputeStatus): Promise<CreditDisputeDto[]> =>
      unwrapApiResponse(
        await client.get<ApiResponse<CreditDisputeDto[]>>('/api/admin/credits/disputes', {
          params: status ? { status } : undefined,
        }),
      ),

    resolveDispute: async (
      disputeId: number,
      payload: ResolveDisputePayload,
    ): Promise<CreditDisputeDto> =>
      unwrapApiResponse(
        await client.post<ApiResponse<CreditDisputeDto>>(
          `/api/admin/credits/disputes/${disputeId}/resolve`,
          payload,
        ),
      ),
  };
}
