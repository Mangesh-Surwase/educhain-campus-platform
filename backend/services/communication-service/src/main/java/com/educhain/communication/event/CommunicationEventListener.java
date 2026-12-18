package com.educhain.communication.event;

import com.educhain.common.events.model.EventEnvelope;
import com.educhain.common.events.outbox.ProcessedEvent;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.communication.config.RabbitConfig;
import com.educhain.communication.repository.ProcessedEventRepository;
import com.educhain.communication.service.NotificationService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Objects;

/**
 * Idempotent RabbitMQ consumers translating domain events into persistent MongoDB notifications and emails.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CommunicationEventListener {

    private static final String CONSUMER_NAME = "communication-service";
    private static final String TEMPLATE_ACTIVITY = "activity-alert";

    private final ProcessedEventRepository processedEventRepository;
    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = RabbitConfig.USER_VERIFIED_QUEUE)
    @Transactional
    public void onUserVerified(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.UserVerifiedPayload> env =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(env.eventId())) return;

            DomainPayloads.UserVerifiedPayload p = env.payload();
            notificationService.upsertUserContact(p.userId(), p.email(), p.fullName());
            notificationService.dispatch(
                    p.userId(),
                    "WELCOME",
                    "Welcome to EduChain Campus Exchange",
                    "Your campus account is verified and 20.00 welcome credits are ready in your wallet.",
                    "/wallet",
                    false,
                    TEMPLATE_ACTIVITY
            );
            markProcessed(env.eventId());
        } catch (Exception ex) {
            throw wrapFailure("user.verified", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.SKILL_LIKED_QUEUE)
    @Transactional
    public void onSkillLiked(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.SkillOfferLikedPayload> env =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(env.eventId())) return;

            DomainPayloads.SkillOfferLikedPayload p = env.payload();
            if (!Objects.equals(p.ownerId(), p.likerId())) {
                String liker = notificationService.resolveName(p.likerId());
                notificationService.dispatch(
                        p.ownerId(),
                        "SKILL_LIKED",
                        "New appreciation on your skill post",
                        liker + " liked your skill offer #" + p.skillOfferId() + ".",
                        "/skills/" + p.skillOfferId(),
                        false,
                        null
                );
            }
            markProcessed(env.eventId());
        } catch (Exception ex) {
            throw wrapFailure("skill.offer_liked", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.SKILL_COMMENTED_QUEUE)
    @Transactional
    public void onSkillCommented(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.SkillOfferCommentedPayload> env =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(env.eventId())) return;

            DomainPayloads.SkillOfferCommentedPayload p = env.payload();
            if (!Objects.equals(p.ownerId(), p.authorId())) {
                String author = notificationService.resolveName(p.authorId());
                String snippet = p.preview() != null ? " \"" + p.preview() + "\"" : "";
                notificationService.dispatch(
                        p.ownerId(),
                        "SKILL_COMMENTED",
                        "New Q&A comment on your skill",
                        author + " commented on skill offer #" + p.skillOfferId() + ":" + snippet,
                        "/skills/" + p.skillOfferId(),
                        false,
                        TEMPLATE_ACTIVITY
                );
            }
            markProcessed(env.eventId());
        } catch (Exception ex) {
            throw wrapFailure("skill.offer_commented", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.EXCHANGE_REQUESTED_QUEUE)
    @Transactional
    public void onExchangeRequested(String rawMessage) {
        try {
            EventEnvelope<Map<String, Object>> env = objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(env.eventId())) return;

            Map<String, Object> p = env.payload();
            Long requestId = asLong(p.get("requestId"));
            Long requesterId = asLong(p.get("requesterId"));
            Long providerId = asLong(p.get("providerId"));
            String requesterName = notificationService.resolveName(requesterId);

            notificationService.dispatch(
                    providerId,
                    "EXCHANGE_REQUESTED",
                    "New skill exchange request",
                    requesterName + " sent an exchange request (#" + requestId + "). Review & propose IST slots.",
                    "/requests",
                    false,
                    TEMPLATE_ACTIVITY
            );
            markProcessed(env.eventId());
        } catch (Exception ex) {
            throw wrapFailure("exchange.requested", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.EXCHANGE_ACCEPTED_QUEUE)
    @Transactional
    public void onExchangeAccepted(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.ExchangeAcceptedPayload> env =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(env.eventId())) return;

            DomainPayloads.ExchangeAcceptedPayload p = env.payload();
            String teacherName = notificationService.resolveName(p.teacherId());
            notificationService.dispatch(
                    p.learnerId(),
                    "EXCHANGE_ACCEPTED",
                    "Exchange request accepted",
                    teacherName + " accepted your request (#" + p.requestId() + "). Confirm your IST slot cleanly.",
                    "/requests",
                    false,
                    TEMPLATE_ACTIVITY
            );
            markProcessed(env.eventId());
        } catch (Exception ex) {
            throw wrapFailure("exchange.accepted", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.EXCHANGE_CANCELLED_QUEUE)
    @Transactional
    public void onExchangeCancelled(String rawMessage) {
        try {
            EventEnvelope<Map<String, Object>> env = objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(env.eventId())) return;

            Map<String, Object> p = env.payload();
            Long requestId = asLong(p.get("requestId"));
            Long actorId = asLong(p.get("actorId"));
            Long requesterId = asLong(p.get("requesterId"));
            Long providerId = asLong(p.get("providerId"));
            Long recipientId = Objects.equals(actorId, requesterId) ? providerId : requesterId;
            boolean late = Boolean.TRUE.equals(p.get("lateCancellation"));

            notificationService.dispatch(
                    recipientId,
                    "EXCHANGE_CANCELLED",
                    "Exchange request cancelled",
                    "Request #" + requestId + " was cancelled" + (late ? " (<2h late notice)." : "."),
                    "/requests",
                    false,
                    TEMPLATE_ACTIVITY
            );
            markProcessed(env.eventId());
        } catch (Exception ex) {
            throw wrapFailure("exchange.cancelled", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.SCHEDULE_CONFIRMED_QUEUE)
    @Transactional
    public void onScheduleConfirmed(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.ScheduleSlotConfirmedPayload> env =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(env.eventId())) return;

            DomainPayloads.ScheduleSlotConfirmedPayload p = env.payload();
            String msg = "Your IST session slot is confirmed for booking #" + p.bookingId() + " (" + p.startAt() + ").";
            notificationService.dispatch(p.teacherId(), "SESSION_CONFIRMED", "Classroom scheduled", msg, "/schedule", false, TEMPLATE_ACTIVITY);
            notificationService.dispatch(p.learnerId(), "SESSION_CONFIRMED", "Classroom scheduled", msg, "/schedule", false, TEMPLATE_ACTIVITY);
            markProcessed(env.eventId());
        } catch (Exception ex) {
            throw wrapFailure("schedule.slot_confirmed", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.SCHEDULE_REMINDER_QUEUE)
    @Transactional
    public void onScheduleReminder(String rawMessage) {
        try {
            EventEnvelope<Map<String, Object>> env = objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(env.eventId())) return;

            Map<String, Object> p = env.payload();
            Long teacherId = asLong(p.get("teacherId"));
            Long learnerId = asLong(p.get("learnerId"));
            String reminderType = String.valueOf(p.getOrDefault("reminderType", "UPCOMING"));
            String startAt = String.valueOf(p.getOrDefault("startAt", ""));
            boolean sendEmail = !"M10".equalsIgnoreCase(reminderType);
            String template = sendEmail ? TEMPLATE_ACTIVITY : null;
            String body = "Reminder (" + reminderType + "): upcoming session starts at " + startAt + ".";

            notificationService.dispatch(teacherId, "SESSION_REMINDER", "Upcoming session reminder", body, "/sessions", false, template);
            notificationService.dispatch(learnerId, "SESSION_REMINDER", "Upcoming session reminder", body, "/sessions", false, template);
            markProcessed(env.eventId());
        } catch (Exception ex) {
            throw wrapFailure("schedule.reminder_due", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.SESSION_COMPLETED_QUEUE)
    @Transactional
    public void onSessionCompleted(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.SessionCompletedPayload> env =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(env.eventId())) return;

            DomainPayloads.SessionCompletedPayload p = env.payload();
            String msg = "Session #" + p.sessionId() + " is completed. Leave a rating to finalize peer feedback.";
            notificationService.dispatch(p.teacherId(), "SESSION_COMPLETED", "Session completed", msg, "/sessions/" + p.sessionId(), false, null);
            notificationService.dispatch(p.learnerId(), "SESSION_COMPLETED", "Session completed — rate your teacher", msg, "/sessions/" + p.sessionId(), false, null);
            markProcessed(env.eventId());
        } catch (Exception ex) {
            throw wrapFailure("session.completed", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.SESSION_NO_SHOW_QUEUE)
    @Transactional
    public void onSessionNoShow(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.SessionNoShowPayload> env =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(env.eventId())) return;

            DomainPayloads.SessionNoShowPayload p = env.payload();
            notificationService.dispatch(
                    p.presentUserId(),
                    "NO_SHOW",
                    "Peer no-show recorded — escrow refunded",
                    "Your peer did not join session #" + p.sessionId() + "; escrowed credits have been refunded.",
                    "/sessions/" + p.sessionId(),
                    false,
                    TEMPLATE_ACTIVITY
            );
            notificationService.dispatch(
                    p.absentUserId(),
                    "NO_SHOW",
                    "Missed session recorded",
                    "No-show was recorded on session #" + p.sessionId() + " with a policy penalty.",
                    "/wallet",
                    false,
                    TEMPLATE_ACTIVITY
            );
            markProcessed(env.eventId());
        } catch (Exception ex) {
            throw wrapFailure("session.no_show", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.REVIEW_SUBMITTED_QUEUE)
    @Transactional
    public void onReviewSubmitted(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.ReviewSubmittedPayload> env =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(env.eventId())) return;

            DomainPayloads.ReviewSubmittedPayload p = env.payload();
            String reviewer = notificationService.resolveName(p.reviewerId());
            notificationService.dispatch(
                    p.revieweeId(),
                    "NEW_REVIEW",
                    "You received a " + p.rating() + "-star review",
                    reviewer + " rated session #" + p.sessionId() + " (" + p.rating() + "/5 stars).",
                    "/u/" + p.revieweeId(),
                    false,
                    null
            );
            markProcessed(env.eventId());
        } catch (Exception ex) {
            throw wrapFailure("review.submitted", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.SAFETY_REPORTED_QUEUE)
    @Transactional
    public void onSafetyReported(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.SessionSafetyReportedPayload> env =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(env.eventId())) return;

            DomainPayloads.SessionSafetyReportedPayload p = env.payload();
            notificationService.dispatch(
                    p.reporterId(),
                    "SAFETY_REPORT_RECEIVED",
                    "Urgent safety report received",
                    "Incident #" + p.incidentId() + " on session #" + p.sessionId() + " has been escalated to Faculty Admin.",
                    "/sessions/" + p.sessionId(),
                    true,
                    "urgent-safety-alert"
            );
            notificationService.sendUrgentAdminAlert(
                    "Session #" + p.sessionId() + " (" + p.severity() + " – " + p.category() + ")",
                    "Incident #" + p.incidentId() + " filed by user #" + p.reporterId()
                            + " against user #" + p.reportedUserId() + ": " + p.description(),
                    "/credits"
            );
            markProcessed(env.eventId());
        } catch (Exception ex) {
            throw wrapFailure("session.safety_reported", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.CREDIT_SETTLED_QUEUE)
    @Transactional
    public void onCreditSettled(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.CreditSettledPayload> env =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(env.eventId())) return;

            DomainPayloads.CreditSettledPayload p = env.payload();
            BigDecimal total = p.amount().add(p.bonus() != null ? p.bonus() : BigDecimal.ZERO);
            notificationService.dispatch(
                    p.teacherId(),
                    "CREDITS_UPDATED",
                    "Session credits settled (+" + total + " Cr)",
                    "Session #" + p.sessionId() + " settled " + total + " Cr into your wallet.",
                    "/wallet",
                    false,
                    null
            );
            markProcessed(env.eventId());
        } catch (Exception ex) {
            throw wrapFailure("credit.settled", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.CREDIT_LOW_BALANCE_QUEUE)
    @Transactional
    public void onCreditLowBalance(String rawMessage) {
        try {
            EventEnvelope<Map<String, Object>> env = objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(env.eventId())) return;

            Map<String, Object> p = env.payload();
            Long userId = asLong(p.get("userId"));
            notificationService.dispatch(
                    userId,
                    "CREDIT_LOW_BALANCE",
                    "Low credit wallet balance",
                    "Your wallet balance is running low (" + p.get("balance") + " Cr). Teach a skill or propose a 0 Cr swap!",
                    "/wallet",
                    false,
                    TEMPLATE_ACTIVITY
            );
            markProcessed(env.eventId());
        } catch (Exception ex) {
            throw wrapFailure("credit.low_balance", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.CREDIT_GRANT_QUEUE)
    @Transactional
    public void onCreditGrantApproved(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.FacultyCreditGrantApprovedPayload> env =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(env.eventId())) return;

            DomainPayloads.FacultyCreditGrantApprovedPayload p = env.payload();
            notificationService.dispatch(
                    p.userId(),
                    "FACULTY_GRANT_APPROVED",
                    "Faculty credit grant approved (+" + p.approvedCredits() + " Cr)",
                    "Faculty Admin awarded " + p.approvedCredits() + " Cr to your wallet."
                            + (p.remarks() != null ? " Note: " + p.remarks() : ""),
                    "/wallet",
                    false,
                    TEMPLATE_ACTIVITY
            );
            markProcessed(env.eventId());
        } catch (Exception ex) {
            throw wrapFailure("credit.faculty_grant_approved", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.CREDIT_REWARD_QUEUE)
    @Transactional
    public void onRewardRedeemed(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.RewardRedeemedPayload> env =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(env.eventId())) return;

            DomainPayloads.RewardRedeemedPayload p = env.payload();
            notificationService.dispatch(
                    p.userId(),
                    "REWARD_REDEEMED",
                    "Reward redemption requested",
                    "Your redemption for \"" + p.rewardTitle() + "\" (" + p.creditsSpent() + " Cr) is queued for Faculty fulfillment.",
                    "/rewards",
                    false,
                    null
            );
            markProcessed(env.eventId());
        } catch (Exception ex) {
            throw wrapFailure("credit.reward_redeemed", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.CHAT_MESSAGE_SENT_QUEUE)
    @Transactional
    public void onChatMessageSent(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.ChatMessageSentPayload> env =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(env.eventId())) return;

            DomainPayloads.ChatMessageSentPayload p = env.payload();
            if (p.recipientId() != null && notificationService.isChatDigestEnabled(p.recipientId())) {
                String senderName = notificationService.resolveName(p.senderId());
                String snippet = (p.preview() != null && !p.preview().isBlank()) ? ": \"" + p.preview() + "\"" : "";
                notificationService.dispatch(
                        p.recipientId(),
                        "CHAT_MESSAGE",
                        "New message from " + senderName,
                        senderName + " sent you a message" + snippet,
                        "/messages?conversationId=" + p.conversationId(),
                        false,
                        TEMPLATE_ACTIVITY
                );
            }
            markProcessed(env.eventId());
        } catch (Exception ex) {
            throw wrapFailure("chat.message_sent", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.MENTOR_APPROVED_QUEUE)
    @Transactional
    public void onMentorApproved(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.MentorApplicationApprovedPayload> env =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(env.eventId())) return;

            DomainPayloads.MentorApplicationApprovedPayload p = env.payload();
            notificationService.dispatch(
                    p.userId(),
                    "MENTOR_APPROVED",
                    "Mentor Application Approved",
                    "Welcome to the EduChain Mentor team! Your mentor profile and office hours are now unlocked.",
                    "/mentorships",
                    true,
                    TEMPLATE_ACTIVITY
            );
            markProcessed(env.eventId());
        } catch (Exception ex) {
            throw wrapFailure("mentor.application_approved", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.MENTOR_REJECTED_QUEUE)
    @Transactional
    public void onMentorRejected(String rawMessage) {
        try {
            EventEnvelope<Map<String, Object>> env = objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(env.eventId())) return;

            Long userId = asLong(env.payload().get("userId"));
            if (userId != null) {
                notificationService.dispatch(
                        userId,
                        "MENTOR_REJECTED",
                        "Mentor Application Update",
                        "Your mentor application was reviewed. Please check the feedback and reapply anytime.",
                        "/status",
                        true,
                        TEMPLATE_ACTIVITY
                );
            }
            markProcessed(env.eventId());
        } catch (Exception ex) {
            throw wrapFailure("mentor.application_rejected", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.MENTORSHIP_STARTED_QUEUE)
    @Transactional
    public void onMentorshipStarted(String rawMessage) {
        try {
            EventEnvelope<Map<String, Object>> env = objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(env.eventId())) return;

            Long mentorshipId = asLong(env.payload().get("mentorshipId"));
            Long mentorId = asLong(env.payload().get("mentorId"));
            Long menteeId = asLong(env.payload().get("menteeId"));
            String goalTitle = String.valueOf(env.payload().getOrDefault("goalTitle", "Mentorship Goal"));

            if (menteeId != null) {
                String mentorName = notificationService.resolveName(mentorId);
                notificationService.dispatch(
                        menteeId,
                        "MENTORSHIP_STARTED",
                        "Mentorship Request Accepted",
                        mentorName + " accepted your mentorship request for \"" + goalTitle + "\".",
                        "/mentorships/" + mentorshipId,
                        true,
                        TEMPLATE_ACTIVITY
                );
            }
            markProcessed(env.eventId());
        } catch (Exception ex) {
            throw wrapFailure("mentorship.started", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.BROADCAST_SCHEDULED_QUEUE)
    @Transactional
    public void onBroadcastScheduled(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.BroadcastScheduledPayload> env =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(env.eventId())) return;

            DomainPayloads.BroadcastScheduledPayload p = env.payload();
            notificationService.dispatch(
                    p.hostId(),
                    "BROADCAST_SCHEDULED",
                    "Broadcast Webinar Published",
                    "Your live webinar \"" + p.title() + "\" is now open for campus registrations.",
                    "/webinars",
                    false,
                    TEMPLATE_ACTIVITY
            );
            markProcessed(env.eventId());
        } catch (Exception ex) {
            throw wrapFailure("mentorship.broadcast_scheduled", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.BROADCAST_REGISTERED_QUEUE)
    @Transactional
    public void onBroadcastRegistered(String rawMessage) {
        try {
            EventEnvelope<Map<String, Object>> env = objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(env.eventId())) return;

            Long hostId = asLong(env.payload().get("hostId"));
            Long studentId = asLong(env.payload().get("studentId"));
            String title = String.valueOf(env.payload().getOrDefault("title", "Broadcast Webinar"));
            if (hostId != null) {
                String studentName = notificationService.resolveName(studentId);
                notificationService.dispatch(
                        hostId,
                        "BROADCAST_REGISTERED",
                        "New Webinar Registration",
                        studentName + " registered for \"" + title + "\".",
                        "/webinars",
                        false,
                        TEMPLATE_ACTIVITY
                );
            }
            markProcessed(env.eventId());
        } catch (Exception ex) {
            throw wrapFailure("mentorship.broadcast_registered", ex);
        }
    }

    private boolean alreadyProcessed(String eventId) {
        return eventId != null && processedEventRepository.existsById(eventId);
    }

    private void markProcessed(String eventId) {
        if (eventId != null) {
            processedEventRepository.save(ProcessedEvent.of(eventId, CONSUMER_NAME));
        }
    }

    private IllegalStateException wrapFailure(String topic, Exception ex) {
        log.error("Failed processing {} event", topic, ex);
        return new IllegalStateException(topic + " processing failed", ex);
    }

    private Long asLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String str && !str.isBlank()) {
            return Long.parseLong(str.trim());
        }
        return null;
    }
}
