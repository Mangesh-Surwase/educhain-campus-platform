package com.educhain.common.events.payload;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Canonical domain event payloads exchanged over {@code educhain.events}.
 */
public final class DomainPayloads {

    private DomainPayloads() {
    }

    public record UserRegisteredPayload(
            Long userId,
            String email,
            String fullName,
            String otpCode,
            String portal
    ) {}

    public record UserVerifiedPayload(
            Long userId,
            String email,
            String fullName,
            String prnNumber,
            Long departmentId,
            Integer yearOfStudy,
            String division,
            String primaryPortal
    ) {}

    public record UserSuspendedPayload(
            Long userId,
            String reason,
            Instant suspendedUntil
    ) {}

    public record SkillOfferLikedPayload(
            Long skillOfferId,
            Long ownerId,
            Long likerId
    ) {}

    public record SkillOfferCommentedPayload(
            Long skillOfferId,
            Long commentId,
            Long ownerId,
            Long authorId,
            String preview
    ) {}

    public record SkillVerifiedPayload(
            Long skillOfferId,
            Long ownerId,
            Long verifierId,
            String level,
            Instant expiresAt
    ) {}

    public record ExchangeAcceptedPayload(
            Long requestId,
            Long teacherId,
            Long learnerId,
            Long skillOfferId,
            Integer estimatedMinutes,
            BigDecimal creditAmount
    ) {}

    public record ScheduleSlotConfirmedPayload(
            Long bookingId,
            Long requestId,
            Long teacherId,
            Long learnerId,
            Instant startAt,
            Instant endAt,
            String type
    ) {}

    public record SessionCompletedPayload(
            Long sessionId,
            Long teacherId,
            Long learnerId,
            Integer durationMinutes,
            Long requestId,
            List<Long> confirmedBy
    ) {}

    public record SessionNoShowPayload(
            Long sessionId,
            Long absentUserId,
            Long presentUserId
    ) {}

    public record SessionSafetyReportedPayload(
            Long incidentId,
            Long sessionId,
            Long reporterId,
            Long reportedUserId,
            String category,
            String severity,
            String description,
            boolean endSessionImmediately
    ) {}

    public record CreditSettledPayload(
            Long sessionId,
            Long teacherId,
            Long learnerId,
            BigDecimal amount,
            BigDecimal bonus
    ) {}

    public record FacultyCreditGrantApprovedPayload(
            Long grantId,
            Long userId,
            BigDecimal approvedCredits,
            Long approvedByAdminId,
            String remarks
    ) {}

    public record RewardRedeemedPayload(
            Long redemptionId,
            Long userId,
            Long rewardId,
            String rewardTitle,
            BigDecimal creditsSpent
    ) {}

    public record ReviewSubmittedPayload(
            Long reviewId,
            Long sessionId,
            Long reviewerId,
            Long revieweeId,
            Integer rating
    ) {}

    public record ReputationUpdatedPayload(
            Long userId,
            BigDecimal bayesianScore,
            Integer ratingCount
    ) {}

    public record MentorApplicationApprovedPayload(
            Long applicationId,
            Long userId,
            List<String> expertiseAreas
    ) {}

    public record BroadcastScheduledPayload(
            Long broadcastId,
            Long hostId,
            String title,
            String topicCategory,
            Instant scheduledStart,
            Integer durationMinutes,
            Integer maxCapacity
    ) {}

    public record ChatMessageSentPayload(
            String conversationId,
            String messageId,
            Long senderId,
            Long recipientId,
            String preview,
            Instant sentAt
    ) {}
}
