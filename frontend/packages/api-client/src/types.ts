export type PortalAudience = 'student' | 'mentor' | 'admin';

export type ErrorCode =
  | 'VALIDATION_ERROR'
  | 'UNAUTHORIZED'
  | 'FORBIDDEN'
  | 'WRONG_PORTAL'
  | 'NOT_FOUND'
  | 'CONFLICT'
  | 'REQUEST_EXPIRED'
  | 'INSUFFICIENT_CREDITS'
  | 'SLOT_UNAVAILABLE'
  | 'USER_BLOCKED'
  | 'ACCOUNT_LOCKED'
  | 'OTP_INVALID'
  | 'OTP_EXPIRED'
  | 'RATE_LIMITED'
  | 'DOMAIN_NOT_ALLOWED'
  | 'MENTOR_NOT_APPROVED'
  | 'INTERNAL_ERROR';

export interface PageMeta {
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface ErrorDetail {
  field: string;
  issue: string;
}

export interface ApiErrorPayload {
  code: ErrorCode | string;
  message: string;
  details?: ErrorDetail[];
}

export interface ApiResponse<T> {
  success: boolean;
  data?: T;
  meta?: PageMeta;
  error?: ApiErrorPayload;
  timestamp: string;
  correlationId?: string;
}

export interface AuthUserSummary {
  id: number;
  fullName: string;
  email: string;
  prnNumber?: string | null;
  departmentId?: number | null;
  yearOfStudy?: number | null;
  division?: string | null;
  primaryPortal: 'STUDENT' | 'MENTOR' | 'ADMIN';
  roles: string[];
  twoFactorEnabled: boolean;
}

export interface AuthTokenResponse {
  accessToken: string;
  expiresIn: number;
  user: AuthUserSummary;
}

export interface RegistrationResponse {
  userId: number;
  email: string;
  status: 'PENDING_VERIFICATION' | 'ACTIVE' | 'SUSPENDED' | 'DELETED';
  primaryPortal: 'STUDENT' | 'MENTOR' | 'ADMIN';
  message: string;
}

export interface AdminLoginChallengeResponse {
  twoFactorRequired: boolean;
  challengeId: string;
  setupRequired: boolean;
  otpauthUri?: string;
  secret?: string;
}

export interface TotpSetupResponse {
  secret: string;
  otpauthUri: string;
}

export interface TotpConfirmResponse {
  enabled: boolean;
  recoveryCodes: string[];
}

export interface DepartmentDto {
  id: number;
  name: string;
  code: string;
}

export interface ProfileResponse {
  userId: number;
  fullName: string;
  displayName?: string | null;
  prnNumber?: string | null;
  departmentId?: number | null;
  departmentName?: string | null;
  departmentCode?: string | null;
  yearOfStudy?: number | null;
  division?: string | null;
  bio?: string | null;
  avatarFileId?: string | null;
  linkedinUrl?: string | null;
  githubUrl?: string | null;
  portfolioUrl?: string | null;
  skillsKnownSummary: string[];
  skillsWantedSummary: string[];
  languages: string[];
  timezone?: string | null;
  onboardingCompleted: boolean;
  profileCompleteness: number;
  reliabilityScore: number;
  transcriptSlug?: string | null;
  updatedAt?: string | null;
}

export interface PublicProfileResponse {
  userId: number;
  fullName: string;
  displayName?: string | null;
  departmentId?: number | null;
  departmentName?: string | null;
  departmentCode?: string | null;
  yearOfStudy?: number | null;
  division?: string | null;
  bio?: string | null;
  avatarFileId?: string | null;
  linkedinUrl?: string | null;
  githubUrl?: string | null;
  portfolioUrl?: string | null;
  skillsKnownSummary: string[];
  skillsWantedSummary: string[];
  languages: string[];
  reliabilityScore: number;
  transcriptSlug?: string | null;
}

export interface OnboardingRequest {
  fullName: string;
  displayName?: string;
  prnNumber: string;
  departmentId: number;
  yearOfStudy: number;
  division: string;
  bio: string;
  skillsKnownSummary: string[];
  skillsWantedSummary: string[];
  languages?: string[];
  linkedinUrl?: string;
  githubUrl?: string;
  portfolioUrl?: string;
}

export interface UpdateProfileRequest {
  fullName: string;
  displayName?: string;
  departmentId?: number;
  yearOfStudy?: number;
  division?: string;
  bio?: string;
  linkedinUrl?: string;
  githubUrl?: string;
  portfolioUrl?: string;
  skillsKnownSummary?: string[];
  skillsWantedSummary?: string[];
  languages?: string[];
  timezone?: string;
}

export type AvailabilityMode = 'ONLINE' | 'CAMPUS' | 'BOTH';
export type AvailabilityExceptionType = 'BLOCKED' | 'EXTRA';

export interface AvailabilitySlotDto {
  id?: number;
  dayOfWeek: number;
  startTime: string;
  endTime: string;
  mode: AvailabilityMode;
}

export interface AvailabilityExceptionDto {
  id?: number;
  exceptionDate: string;
  startTime: string;
  endTime: string;
  type: AvailabilityExceptionType;
}

export interface AvailabilityResponse {
  weeklySlots: AvailabilitySlotDto[];
  exceptions: AvailabilityExceptionDto[];
}

export type FileBucket = 'avatars' | 'skill-media' | 'attachments' | 'mentor-docs';

export interface FileUploadResponse {
  fileId: string;
  bucket: string;
  originalFilename: string;
  mimeType: string;
  sizeBytes: number;
  checksumSha256: string;
}

export interface PresignedUrlResponse {
  fileId: string;
  url: string;
  expiresAt: string;
}

export type AchievementCategory =
  | 'HACKATHON'
  | 'PLACEMENT'
  | 'CERTIFICATION'
  | 'COMPETITION'
  | 'OTHER';

export interface CreateAchievementRequest {
  title: string;
  category: AchievementCategory;
  issuer?: string;
  achievedDate?: string;
  description?: string;
  proofFileId?: string;
}

export interface AchievementDto {
  id: number;
  title: string;
  category: AchievementCategory | string;
  issuer?: string | null;
  achievedDate?: string | null;
  description?: string | null;
  proofFileId?: string | null;
  proofUrl?: string | null;
  createdAt: string;
}

export interface ShowcaseResponse {
  profile: PublicProfileResponse;
  avatarUrl?: string | null;
  achievements: AchievementDto[];
}

export interface PublicTranscriptResponse {
  transcriptSlug: string;
  fullName: string;
  departmentName?: string | null;
  departmentCode?: string | null;
  yearOfStudy?: number | null;
  division?: string | null;
  bio?: string | null;
  githubUrl?: string | null;
  linkedinUrl?: string | null;
  portfolioUrl?: string | null;
  skillsKnownSummary: string[];
  reliabilityScore: number;
  achievements: AchievementDto[];
  generatedAt: string;
}

export interface PrivacySettingsDto {
  showEmail: boolean;
  showYear: boolean;
  showCredits: boolean;
  showInLeaderboard: boolean;
  showTranscript: boolean;
  searchable: boolean;
}

export type NotificationChannel = 'IN_APP' | 'EMAIL';
export type NotificationEventGroup =
  | 'EXCHANGE'
  | 'SESSION'
  | 'CREDIT'
  | 'MENTORSHIP'
  | 'SAFETY'
  | 'ANNOUNCEMENT';

export interface NotificationPreferenceDto {
  channel: NotificationChannel | string;
  eventGroup: NotificationEventGroup | string;
  enabled: boolean;
  quietStart?: string | null;
  quietEnd?: string | null;
}

export interface BlockedUserDto {
  blockedUserId: number;
  fullName: string;
  blockedAt: string;
}

export type SkillLevel = 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED';
export type DeliveryMode = 'ONLINE' | 'CAMPUS' | 'BOTH';
export type OfferStatus = 'ACTIVE' | 'PAUSED' | 'HIDDEN' | 'DELETED';
export type NeedUrgency = 'LOW' | 'MEDIUM' | 'HIGH';
export type NeedStatus = 'OPEN' | 'FULFILLED' | 'CLOSED';
export type BountyStatus = 'NONE' | 'OPEN' | 'CLAIMED' | 'FULFILLED' | 'EXPIRED';
export type SkillMediaType = 'IMAGE' | 'CERTIFICATE' | 'SCREENSHOT';
export type SkillProofType = 'LINK' | 'FILE' | 'CERTIFICATE' | 'PROJECT';
export type SkillVerificationStatus =
  | 'REQUESTED'
  | 'IN_REVIEW'
  | 'VERIFIED'
  | 'NEEDS_EVIDENCE'
  | 'REJECTED';

export interface SkillItemDto {
  id: number;
  name: string;
  slug: string;
  aliases: string[];
}

export interface SkillCategoryTreeDto {
  id: number;
  name: string;
  slug: string;
  icon?: string | null;
  sortOrder: number;
  skills: SkillItemDto[];
}

export interface SkillTeacherSummaryDto {
  userId: number;
  fullName: string;
  departmentCode?: string | null;
  yearOfStudy?: number | null;
  avatarUrl?: string | null;
  reliabilityScore?: number | null;
}

export interface SkillOfferDto {
  id: number;
  ownerId: number;
  skillId: number;
  skillName: string;
  categoryId: number;
  categoryName: string;
  title: string;
  description: string;
  level: SkillLevel | string;
  mode: DeliveryMode | string;
  creditRatePerHour: number;
  sessionLengthOptions: number[];
  status: OfferStatus | string;
  verifiedLevel?: string | null;
  verifiedBy?: number | null;
  verifiedUntil?: string | null;
  avgRating: number;
  sessionsCount: number;
  likesCount: number;
  commentsCount: number;
  tags: string[];
  createdAt: string;
  updatedAt: string;
}

export interface SkillCardDto {
  id: number;
  ownerId: number;
  teacher?: SkillTeacherSummaryDto | null;
  skillId: number;
  skillName: string;
  categoryId: number;
  categoryName: string;
  title: string;
  description: string;
  level: SkillLevel | string;
  mode: DeliveryMode | string;
  creditRatePerHour: number;
  sessionLengthOptions: number[];
  verifiedLevel?: string | null;
  verifiedUntil?: string | null;
  avgRating: number;
  sessionsCount: number;
  likesCount: number;
  commentsCount: number;
  likedByMe: boolean;
  bookmarkedByMe: boolean;
  thumbnailUrl?: string | null;
  tags: string[];
  createdAt: string;
}

export interface SkillMediaDto {
  id: number;
  fileId: string;
  url?: string | null;
  mediaType: SkillMediaType | string;
  caption?: string | null;
  sortOrder: number;
  createdAt: string;
}

export interface SkillProofDto {
  id: number;
  offerId: number;
  type: SkillProofType | string;
  urlOrFileId: string;
  resolvedUrl?: string | null;
  description?: string | null;
  createdAt: string;
}

export interface SkillCommentDto {
  id: number;
  offerId: number;
  authorId: number;
  authorName: string;
  parentCommentId?: number | null;
  content: string;
  createdAt: string;
  updatedAt: string;
}

export interface SkillOfferDetailDto {
  offer: SkillOfferDto;
  teacher?: SkillTeacherSummaryDto | null;
  media: SkillMediaDto[];
  proofs: SkillProofDto[];
  comments: SkillCommentDto[];
  likedByMe: boolean;
  bookmarkedByMe: boolean;
  verificationStatus: string;
}

export interface SaveSkillOfferRequest {
  skillId: number;
  title: string;
  description: string;
  level: SkillLevel;
  mode: DeliveryMode;
  creditRatePerHour: number;
  sessionLengthOptions: number[];
  tags?: string[];
}

export interface LearningNeedDto {
  id: number;
  ownerId: number;
  ownerName: string;
  skillId: number;
  skillName: string;
  categoryName: string;
  title: string;
  description: string;
  desiredLevel: SkillLevel | string;
  urgency: NeedUrgency | string;
  budgetCredits: number;
  status: NeedStatus | string;
  bountyStatus: BountyStatus | string;
  expiresAt?: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface CreateLearningNeedRequest {
  skillId: number;
  title: string;
  description: string;
  desiredLevel: SkillLevel;
  urgency: NeedUrgency;
  budgetCredits: number;
  bountyOpen: boolean;
  expiresAt?: string;
}

export interface SuggestedTeacherDto {
  offer: SkillCardDto;
  score: number;
  sharedWeeklySlots: number;
  reason: string;
}

export interface AddOfferMediaRequest {
  fileId: string;
  mediaType: SkillMediaType;
  caption?: string;
  sortOrder: number;
}

export interface AddSkillProofRequest {
  type: SkillProofType;
  urlOrFileId: string;
  description?: string;
}

export interface VerificationRequestDto {
  id: number;
  offerId: number;
  offerTitle: string;
  skillName: string;
  ownerId: number;
  ownerName: string;
  requestedAt: string;
  assignedMentorId?: number | null;
  status: SkillVerificationStatus | string;
  level?: SkillLevel | string | null;
  remarks?: string | null;
  decidedAt?: string | null;
  proofs: SkillProofDto[];
}

export interface VerificationDecisionRequest {
  outcome: 'VERIFIED' | 'NEEDS_EVIDENCE' | 'REJECTED';
  level?: SkillLevel;
  remarks?: string;
}

export interface SkillSearchParams {
  q?: string;
  categoryId?: number;
  skillId?: number;
  level?: SkillLevel;
  mode?: DeliveryMode;
  department?: string;
  minRating?: number;
  verifiedOnly?: boolean;
  sort?: 'newest' | 'rating' | 'popular' | 'rate_asc';
  page?: number;
  size?: number;
}

export interface PagedSkillCardsResponse {
  items: SkillCardDto[];
  meta: PageMeta;
}

export type ExchangeType = 'LEARN' | 'SWAP' | 'MENTOR';

export type ExchangeStatus =
  | 'DRAFT'
  | 'PENDING'
  | 'ACCEPTED'
  | 'DECLINED'
  | 'EXPIRED'
  | 'SCHEDULED'
  | 'CANCELLED'
  | 'COMPLETED';

export type CounterProposalStatus = 'PENDING' | 'ACCEPTED' | 'SUPERSEDED' | 'DECLINED';

export type SlotProposalStatus = 'PROPOSED' | 'ACCEPTED' | 'REJECTED' | 'EXPIRED';

export type BookingStatus = 'CONFIRMED' | 'CANCELLED' | 'COMPLETED';

export type MeetingType = 'ONE_ON_ONE' | 'OFFICE_HOUR';

export interface ExchangeRequestDto {
  id: number;
  requesterId: number;
  requesterName: string;
  providerId: number;
  providerName: string;
  offerId: number;
  offerTitle: string;
  skillName: string;
  type: ExchangeType;
  message: string;
  estimatedMinutes: number;
  creditAmount: number;
  swapOfferId?: number | null;
  bountyNeedId?: number | null;
  agenda?: string | null;
  prepLinks: string[];
  status: ExchangeStatus;
  expiresAt?: string | null;
  acceptedAt?: string | null;
  scheduledAt?: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface ExchangeStatusHistoryDto {
  id: number;
  fromStatus?: ExchangeStatus | null;
  toStatus: ExchangeStatus;
  actorId: number;
  reason?: string | null;
  createdAt: string;
}

export interface CounterProposalDto {
  id: number;
  proposerId: number;
  proposedMinutes: number;
  proposedCredit: number;
  note?: string | null;
  status: CounterProposalStatus;
  createdAt: string;
  decidedAt?: string | null;
}

export interface SlotProposalDto {
  id: number;
  requestId: number;
  proposerId: number;
  startAt: string;
  endAt: string;
  mode: DeliveryMode;
  status: SlotProposalStatus;
  createdAt: string;
}

export interface ExchangeRequestDetailDto {
  request: ExchangeRequestDto;
  history: ExchangeStatusHistoryDto[];
  counterProposals: CounterProposalDto[];
  slotProposals: SlotProposalDto[];
}

export interface CreateExchangeRequestPayload {
  offerId: number;
  type?: ExchangeType;
  message: string;
  estimatedMinutes: number;
  swapOfferId?: number;
  bountyNeedId?: number;
  agenda?: string;
  prepLinks?: string[];
}

export interface ProposedSlotInput {
  startAt: string;
  endAt: string;
  mode?: DeliveryMode;
}

export interface AcceptExchangeRequestPayload {
  proposedSlots?: ProposedSlotInput[];
  note?: string;
}

export interface CounterProposeRequestPayload {
  proposedMinutes: number;
  note?: string;
}

export interface ReasonRequestPayload {
  reason?: string;
}

export interface FreeSlotDto {
  startAt: string;
  endAt: string;
  mode: DeliveryMode;
  istDate: string;
  istStartTime: string;
  istEndTime: string;
}

export interface ProposeSlotsRequestPayload {
  requestId: number;
  slots: ProposedSlotInput[];
}

export interface RescheduleBookingRequestPayload {
  startAt: string;
  endAt: string;
  mode?: DeliveryMode;
  reason?: string;
}

export interface BookingDto {
  id: number;
  requestId: number;
  teacherId: number;
  teacherName: string;
  learnerId: number;
  learnerName: string;
  offerTitle: string;
  skillName: string;
  startAt: string;
  endAt: string;
  mode: DeliveryMode;
  meetingType: MeetingType;
  status: BookingStatus;
  rescheduleCount: number;
  agenda?: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface ExchangeListParams {
  role?: 'sent' | 'received';
  status?: ExchangeStatus;
  page?: number;
  size?: number;
}

export interface PagedExchangeRequestsResponse {
  items: ExchangeRequestDto[];
  meta: PageMeta;
}

export type SessionStatus =
  | 'SCHEDULED'
  | 'LIVE'
  | 'AWAITING_CONFIRMATION'
  | 'COMPLETED'
  | 'CANCELLED'
  | 'NO_SHOW_TEACHER'
  | 'NO_SHOW_LEARNER'
  | 'DISPUTED'
  | 'RESOLVED_BY_ADMIN';

export type SessionMode = 'PEER_1ON1' | 'MENTOR_1ON1' | 'BROADCAST_WEBINAR';

export type VideoProviderType = 'JITSI' | 'AGORA';

export type ParticipantRole = 'TEACHER' | 'LEARNER' | 'MENTOR' | 'MENTEE' | 'HOST' | 'ATTENDEE';

export type NoteVisibility = 'BOTH' | 'PRIVATE';

export type SafetyCategory =
  | 'HARASSMENT'
  | 'INAPPROPRIATE_LANGUAGE'
  | 'UNSAFE_BEHAVIOR'
  | 'SPAM'
  | 'OTHER';

export type SafetySeverity = 'HIGH' | 'CRITICAL';

export type ReviewStatus = 'VISIBLE' | 'HIDDEN';

export interface SessionParticipantDto {
  userId: number;
  fullName: string;
  role: ParticipantRole;
  firstJoinAt?: string | null;
  lastLeaveAt?: string | null;
  totalSeconds: number;
  confirmedAt?: string | null;
}

export interface SessionDto {
  id: number;
  bookingId?: number | null;
  requestId?: number | null;
  teacherId: number;
  teacherName: string;
  learnerId?: number | null;
  learnerName?: string | null;
  roomName: string;
  scheduledStart: string;
  scheduledEnd: string;
  actualStart?: string | null;
  actualEnd?: string | null;
  effectiveMinutes: number;
  status: SessionStatus;
  noShowUserId?: number | null;
  provider: VideoProviderType;
  sessionMode: SessionMode;
  maxParticipants: number;
  safetyFlagged: boolean;
  agenda?: string | null;
  prepLinks: string[];
  disputeReason?: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface SessionDetailDto {
  session: SessionDto;
  participants: SessionParticipantDto[];
}

export interface JoinTokenResponse {
  sessionId: number;
  provider: VideoProviderType;
  domain: string;
  roomName: string;
  jwt?: string | null;
  moderator: boolean;
  sessionMode: SessionMode;
  expiresAt: string;
}

export interface SessionNoteRequestPayload {
  content: string;
  visibility?: NoteVisibility;
}

export interface SessionNoteDto {
  id: number;
  sessionId: number;
  authorId: number;
  authorName: string;
  content: string;
  visibility: NoteVisibility;
  createdAt: string;
  updatedAt: string;
}

export interface DisputeSessionRequestPayload {
  reason: string;
}

export interface SafetyReportRequestPayload {
  reportedUserId?: number;
  category: SafetyCategory;
  severity: SafetySeverity;
  description: string;
  endSessionImmediately: boolean;
}

export interface SafetyIncidentDto {
  id: number;
  sessionId: number;
  reporterId: number;
  reportedUserId?: number | null;
  category: SafetyCategory;
  severity: SafetySeverity;
  description: string;
  endSessionImmediately: boolean;
  createdAt: string;
}

export interface CreateReviewRequestPayload {
  sessionId: number;
  rating: number;
  comment?: string;
  tags?: string[];
  isPublic?: boolean;
}

export interface UpdateReviewRequestPayload {
  rating: number;
  comment?: string;
  tags?: string[];
}

export interface ReviewDto {
  id: number;
  sessionId: number;
  reviewerId: number;
  reviewerName: string;
  revieweeId: number;
  revieweeName: string;
  roleOfReviewee: string;
  rating: number;
  comment?: string | null;
  tags: string[];
  isPublic: boolean;
  status: ReviewStatus;
  editedUntil?: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface ReputationSummaryDto {
  userId: number;
  ratingCount: number;
  ratingSum: number;
  bayesianScore: number;
  completedSessions: number;
  noShows: number;
  reliability: number;
  updatedAt: string;
}

export interface UserReviewsPageDto {
  reputation: ReputationSummaryDto;
  reviews: ReviewDto[];
}

export interface PagedUserReviewsResponse {
  data: UserReviewsPageDto;
  meta: PageMeta;
}

export interface PendingReviewItemDto {
  sessionId: number;
  revieweeId: number;
  revieweeName: string;
  roleOfReviewee: string;
  scheduledStart: string;
  actualEnd?: string | null;
  effectiveMinutes: number;
  status: SessionStatus;
}

export type LedgerEntryType =
  | 'WELCOME_BONUS'
  | 'ESCROW_HOLD'
  | 'ESCROW_RELEASE'
  | 'TEACH_EARN'
  | 'LEARN_SPEND'
  | 'QUALITY_BONUS'
  | 'PENALTY'
  | 'DECAY'
  | 'ADMIN_ADJUST'
  | 'REFUND'
  | 'FACULTY_CREDIT_GRANT'
  | 'REWARD_REDEEM';

export interface WalletDto {
  userId: number;
  balance: number;
  escrowHeld: number;
  lifetimeEarned: number;
  lifetimeSpent: number;
  earnedThisMonth: number;
  monthlyEarnCap: number;
  frozen: boolean;
  updatedAt: string;
}

export interface LedgerEntryDto {
  id: number;
  entryType: LedgerEntryType;
  amount: number;
  balanceAfter: number;
  escrowAfter: number;
  relatedType?: string | null;
  relatedId?: number | null;
  counterpartyUserId?: number | null;
  description: string;
  createdAt: string;
}

export interface PagedLedgerResponse {
  items: LedgerEntryDto[];
  meta: PageMeta;
}

export interface LedgerListParams {
  entryType?: LedgerEntryType;
  page?: number;
  size?: number;
}

export interface CreditEstimateDto {
  offerId: number;
  offerTitle: string;
  minutes: number;
  hourlyRate: number;
  estimatedCost: number;
  verifiedOffer: boolean;
  currentBalance: number;
  sufficientBalance: boolean;
}

export type RewardCategory = 'COLLEGE_CREDIT' | 'EVENT_PASS' | 'CERTIFICATE' | 'PERK';

export type RedemptionStatus = 'REQUESTED' | 'APPROVED' | 'FULFILLED' | 'REJECTED';

export interface RewardCatalogItemDto {
  id: number;
  title: string;
  description: string;
  category: RewardCategory;
  creditCost: number;
  stockRemaining: number;
  active: boolean;
  updatedAt: string;
}

export interface RewardRedemptionDto {
  id: number;
  userId: number;
  userName?: string | null;
  rewardId: number;
  rewardTitle: string;
  creditsSpent: number;
  status: RedemptionStatus;
  reviewedBy?: number | null;
  remarks?: string | null;
  fulfilledAt?: string | null;
  createdAt: string;
}

export type DisputeStatus = 'OPEN' | 'RESOLVED';

export interface CreditDisputeDto {
  id: number;
  sessionId: number;
  raisedBy: number;
  raisedByName?: string | null;
  reason: string;
  status: DisputeStatus;
  resolution?: string | null;
  resolvedBy?: number | null;
  resolvedAt?: string | null;
  createdAt: string;
}

export interface CreateDisputePayload {
  sessionId: number;
  reason: string;
}

export type LeaderboardScope = 'global' | 'dept' | 'skill';

export type LeaderboardPeriod = 'month' | 'all';

export interface LeaderboardEntryDto {
  rank: number;
  userId: number;
  fullName: string;
  departmentCode?: string | null;
  avatarUrl?: string | null;
  scoreCredits: number;
  reliabilityScore?: number | null;
}

export type GrantSourceType =
  | 'SESSION_RATING_MILESTONE'
  | 'BROADCAST_HOST'
  | 'MENTOR_IMPACT'
  | 'FACULTY_AWARD';

export type GrantStatus = 'PENDING_APPROVAL' | 'APPROVED' | 'REJECTED';

export interface CollegeCreditGrantDto {
  id: number;
  userId: number;
  userName: string;
  departmentCode?: string | null;
  sourceType: GrantSourceType;
  suggestedCredits: number;
  approvedCredits?: number | null;
  avgRatingSnapshot?: number | null;
  sessionsCountSnapshot?: number | null;
  status: GrantStatus;
  reviewedByAdminId?: number | null;
  remarks?: string | null;
  decidedAt?: string | null;
  createdAt: string;
}

export interface CreditPolicyDto {
  id: number;
  version: number;
  effectiveFrom: string;
  welcomeBonus: number;
  baseRatePerHour: number;
  minRate: number;
  maxRate: number;
  qualityMultiplierJson: string;
  verifiedBonusPercent: number;
  monthlyEarnCap: number;
  monthlyDecayPercent: number;
  cancellationPenalty: number;
  noShowPenalty: number;
  active: boolean;
  createdAt: string;
}

export interface CreateCreditPolicyPayload {
  welcomeBonus: number;
  baseRatePerHour: number;
  minRate: number;
  maxRate: number;
  verifiedBonusPercent: number;
  monthlyEarnCap: number;
  monthlyDecayPercent: number;
  cancellationPenalty: number;
  noShowPenalty: number;
}

export interface AdminCreditAdjustmentPayload {
  userId: number;
  amount: number;
  reason: string;
}

export interface CreateGrantPayload {
  userId: number;
  sourceType: GrantSourceType;
  suggestedCredits: number;
  remarks?: string;
  autoApprove?: boolean;
}

export interface GrantDecisionPayload {
  approve: boolean;
  approvedCredits?: number;
  remarks?: string;
}

export interface SaveRewardCatalogPayload {
  title: string;
  description: string;
  category: RewardCategory;
  creditCost: number;
  stockRemaining: number;
  active?: boolean;
}

export interface RedemptionDecisionPayload {
  status: RedemptionStatus;
  remarks?: string;
}

export interface ResolveDisputePayload {
  resolution: string;
  creditUserId?: number;
  adjustmentAmount?: number;
}

export interface NotificationDto {
  id: string;
  userId: number;
  type: string;
  title: string;
  body: string;
  deepLink?: string | null;
  urgent: boolean;
  channelStatus: Record<string, string>;
  readAt?: string | null;
  createdAt: string;
}

export interface PagedNotificationsResponse {
  items: NotificationDto[];
  meta: PageMeta;
}

export interface NotificationPreferencesDto {
  userId: number;
  emailEnabled: boolean;
  inAppEnabled: boolean;
  chatDigestEnabled: boolean;
  quietHoursStart?: string | null;
  quietHoursEnd?: string | null;
  updatedAt: string;
}

export interface UpdateNotificationPreferencesPayload {
  emailEnabled: boolean;
  inAppEnabled: boolean;
  chatDigestEnabled: boolean;
  quietHoursStart?: string | null;
  quietHoursEnd?: string | null;
}

export interface ChatAttachmentDto {
  fileId: string;
  name: string;
  size: number;
  mime?: string | null;
}

export interface ChatMessageDto {
  id: string;
  conversationId: string;
  senderId: number;
  text: string;
  attachments: ChatAttachmentDto[];
  readBy: number[];
  deliveryState: 'SENT' | 'DELIVERED' | 'READ' | string;
  createdAt: string;
}

export interface LastMessageDto {
  senderId: number;
  text: string;
  at: string;
}

export interface ConversationDto {
  id: string;
  type: 'DIRECT' | 'GROUP' | string;
  participantIds: number[];
  peerId?: number | null;
  peerName: string;
  peerAvatarFileId?: string | null;
  peerOnline: boolean;
  contextType: 'GENERAL' | 'REQUEST' | 'SESSION' | 'MENTORSHIP' | string;
  contextId?: number | null;
  lastMessage?: LastMessageDto | null;
  unreadCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface StartConversationPayload {
  participantId: number;
  contextType?: 'GENERAL' | 'REQUEST' | 'SESSION' | 'MENTORSHIP';
  contextId?: number;
}

export interface SendChatMessagePayload {
  conversationId: string;
  text?: string;
  attachments?: ChatAttachmentDto[];
}

export interface TypingIndicatorEvent {
  conversationId: string;
  userId: number;
  typing: boolean;
  at: string;
}

export interface ReadReceiptEvent {
  conversationId: string;
  readerId: number;
  readAt: string;
}

export type MentorType = 'SENIOR_STUDENT' | 'ALUMNI' | 'FACULTY' | 'TA' | 'CLUB_LEAD';
export type MentorApplicationStatus = 'SUBMITTED' | 'UNDER_REVIEW' | 'APPROVED' | 'REJECTED';
export type MentorshipRequestStatus = 'PENDING' | 'ACCEPTED' | 'DECLINED' | 'CANCELLED';
export type MentorshipStatus = 'ACTIVE' | 'COMPLETED' | 'PAUSED' | 'CANCELLED';
export type GoalStatus = 'ACTIVE' | 'COMPLETED' | 'DROPPED';
export type ActionItemStatus = 'OPEN' | 'IN_PROGRESS' | 'DONE';
export type MentorNoteVisibility = 'SHARED' | 'MENTOR_PRIVATE';
export type NoteType = 'GENERAL' | 'MOCK_INTERVIEW_RUBRIC';
export type BroadcastCategory = 'PLACEMENT_EXPERIENCE' | 'TECH_TALK' | 'RESUME_CLINIC' | 'WORKSHOP_QNA';
export type BroadcastStatus = 'PUBLISHED' | 'LIVE' | 'COMPLETED' | 'CANCELLED';
export type BroadcastRegistrationStatus = 'REGISTERED' | 'CANCELLED' | 'ATTENDED';

export interface MentorApplicationDto {
  id: number;
  userId: number;
  applicantName: string;
  type: MentorType;
  yearOrDesignation: string;
  expertiseAreas: string[];
  achievements: string;
  proofFileIds: string[];
  motivation: string;
  status: MentorApplicationStatus;
  reviewedBy?: number | null;
  reviewNote?: string | null;
  reviewedAt?: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface SubmitMentorApplicationPayload {
  type: MentorType;
  yearOrDesignation: string;
  expertiseAreas: string[];
  achievements: string;
  proofFileIds?: string[];
  motivation: string;
}

export interface MentorProfileDto {
  userId: number;
  fullName: string;
  departmentCode?: string | null;
  yearOfStudy?: number | null;
  avatarUrl?: string | null;
  headline: string;
  expertiseAreas: string[];
  mentoringStyle?: string | null;
  languages: string[];
  maxActiveMentees: number;
  activeMenteesCount: number;
  acceptingMentees: boolean;
  mentorPoints: number;
  totalHours: number;
  rating: number;
  verificationsCompleted: number;
  broadcastsHosted: number;
  updatedAt: string;
}

export interface UpdateMentorProfilePayload {
  headline: string;
  expertiseAreas: string[];
  mentoringStyle?: string;
  languages?: string[];
  maxActiveMentees: number;
  acceptingMentees: boolean;
}

export interface MentorImpactDto {
  userId: number;
  mentorPoints: number;
  totalHours: number;
  rating: number;
  activeMenteesCount: number;
  maxActiveMentees: number;
  completedMentorshipsCount: number;
  verificationsCompleted: number;
  broadcastsHosted: number;
}

export interface MentorshipRequestDto {
  id: number;
  mentorId: number;
  mentorName: string;
  menteeId: number;
  menteeName: string;
  goalTitle: string;
  goalDescription: string;
  targetDate?: string | null;
  status: MentorshipRequestStatus;
  declineReason?: string | null;
  createdAt: string;
  decidedAt?: string | null;
}

export interface MentorshipSummaryDto {
  id: number;
  mentorId: number;
  mentorName: string;
  menteeId: number;
  menteeName: string;
  status: MentorshipStatus;
  startedAt: string;
  endedAt?: string | null;
  outcomeSummary?: string | null;
}

export interface MilestoneDto {
  id: number;
  goalId: number;
  title: string;
  dueDate?: string | null;
  completedAt?: string | null;
  createdAt: string;
}

export interface GoalDto {
  id: number;
  mentorshipId: number;
  title: string;
  description?: string | null;
  targetDate?: string | null;
  status: GoalStatus;
  createdAt: string;
  milestones: MilestoneDto[];
}

export interface CheckInDto {
  id: number;
  mentorshipId: number;
  authorId: number;
  weekNo: number;
  mood: number;
  progressText: string;
  blockers?: string | null;
  mentorFeedback?: string | null;
  createdAt: string;
}

export interface ActionItemDto {
  id: number;
  mentorshipId: number;
  title: string;
  assignedTo: number;
  dueDate?: string | null;
  status: ActionItemStatus;
  createdAt: string;
}

export interface MentorNoteDto {
  id: number;
  mentorshipId: number;
  authorId: number;
  content: string;
  visibility: MentorNoteVisibility;
  noteType: NoteType;
  createdAt: string;
}

export interface MentorshipWorkspaceDto {
  mentorship: MentorshipSummaryDto;
  goals: GoalDto[];
  checkIns: CheckInDto[];
  actionItems: ActionItemDto[];
  notes: MentorNoteDto[];
}

export interface OfficeHourSlotDto {
  id: number;
  mentorId: number;
  mentorName: string;
  weekday?: string | null;
  specificDate?: string | null;
  startTime: string;
  endTime: string;
  capacity: number;
  bookedCount: number;
  mode: 'ONLINE' | 'CAMPUS' | 'HYBRID' | string;
  topic: string;
  recurring: boolean;
  active: boolean;
  createdAt: string;
}

export interface CreateOfficeHourPayload {
  weekday?: string;
  specificDate?: string;
  startTime: string;
  endTime: string;
  capacity: number;
  mode: 'ONLINE' | 'CAMPUS' | 'HYBRID';
  topic: string;
  recurring: boolean;
}

export interface OfficeHourBookingDto {
  id: number;
  slotId: number;
  mentorId: number;
  mentorName: string;
  studentId: number;
  studentName: string;
  bookingDate: string;
  topicNote?: string | null;
  status: 'BOOKED' | 'COMPLETED' | 'CANCELLED' | string;
  sessionId?: number | null;
  createdAt: string;
}

export interface BroadcastSessionDto {
  id: number;
  hostId: number;
  hostName: string;
  title: string;
  topicCategory: BroadcastCategory;
  companyOrTag?: string | null;
  description: string;
  scheduledStart: string;
  durationMinutes: number;
  maxCapacity: number;
  registeredCount: number;
  status: BroadcastStatus;
  sessionId?: number | null;
  registeredByMe: boolean;
  createdAt: string;
}

export interface CreateBroadcastPayload {
  title: string;
  topicCategory: BroadcastCategory;
  companyOrTag?: string;
  description: string;
  scheduledStart: string;
  durationMinutes: number;
  maxCapacity: number;
}

export interface BroadcastRegistrationDto {
  id: number;
  broadcastId: number;
  studentId: number;
  studentName: string;
  questionPrompt?: string | null;
  status: BroadcastRegistrationStatus;
  registeredAt: string;
}

export type ReportTargetType = 'USER' | 'SKILL_OFFER' | 'REVIEW' | 'SESSION' | 'COMMENT';
export type ReportPriority = 'NORMAL' | 'URGENT';
export type ReportStatus = 'OPEN' | 'IN_REVIEW' | 'RESOLVED' | 'DISMISSED';
export type ModerationActionType =
  | 'DISMISS'
  | 'WARN'
  | 'HIDE_CONTENT'
  | 'SUSPEND_1D'
  | 'SUSPEND_7D'
  | 'SUSPEND_30D'
  | 'BAN'
  | 'UNSUSPEND';
export type AnnouncementPortal = 'ALL' | 'STUDENT' | 'MENTOR';

export interface AdminReportDto {
  id: number;
  reporterId: number;
  targetType: ReportTargetType;
  targetId: number;
  reportedUserId?: number | null;
  reason: string;
  category?: string | null;
  severity?: string | null;
  priority: ReportPriority;
  sessionId?: number | null;
  incidentId?: number | null;
  incidentSnapshotJson?: string | null;
  status: ReportStatus;
  assignedAdminId?: number | null;
  resolutionNote?: string | null;
  createdAt: string;
  resolvedAt?: string | null;
}

export interface ModerationActionDto {
  id: number;
  reportId?: number | null;
  adminId: number;
  targetUserId?: number | null;
  actionType: ModerationActionType;
  note?: string | null;
  suspendedUntil?: string | null;
  createdAt: string;
}

export interface UserModerationHistoryDto {
  userId: number;
  reports: AdminReportDto[];
  actions: ModerationActionDto[];
}

export interface AnnouncementDto {
  id: number;
  adminId: number;
  title: string;
  message: string;
  targetPortal: AnnouncementPortal;
  active: boolean;
  createdAt: string;
  expiresAt?: string | null;
}

export interface AuditLogDto {
  id: number;
  actorId: number;
  action: string;
  entityType: string;
  entityId: string;
  detailsJson?: string | null;
  createdAt: string;
}

export interface AnalyticsOverviewDto {
  totalReports: number;
  openReports: number;
  openUrgentReports: number;
  resolvedReports: number;
  totalSuspensions: number;
  activeAnnouncements: number;
  auditLogCount: number;
}

export interface AnalyticsTrendDto {
  date: string;
  urgentReportsOpened: number;
  reportsResolved: number;
  suspensionsIssued: number;
  mentorsApproved: number;
  announcementsPublished: number;
}
