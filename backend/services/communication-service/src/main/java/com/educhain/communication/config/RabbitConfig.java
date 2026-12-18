package com.educhain.communication.config;

import com.educhain.common.events.model.EventTopics;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ topic exchange and durable DLQ-backed notification consumer queues for {@code communication-service}.
 */
@Configuration
public class RabbitConfig {

    public static final String USER_VERIFIED_QUEUE = "communication-service.user_verified.q";
    public static final String SKILL_LIKED_QUEUE = "communication-service.skill_liked.q";
    public static final String SKILL_COMMENTED_QUEUE = "communication-service.skill_commented.q";
    public static final String EXCHANGE_REQUESTED_QUEUE = "communication-service.exchange_requested.q";
    public static final String EXCHANGE_ACCEPTED_QUEUE = "communication-service.exchange_accepted.q";
    public static final String EXCHANGE_CANCELLED_QUEUE = "communication-service.exchange_cancelled.q";
    public static final String SCHEDULE_CONFIRMED_QUEUE = "communication-service.schedule_confirmed.q";
    public static final String SCHEDULE_REMINDER_QUEUE = "communication-service.schedule_reminder.q";
    public static final String SESSION_COMPLETED_QUEUE = "communication-service.session_completed.q";
    public static final String SESSION_NO_SHOW_QUEUE = "communication-service.session_no_show.q";
    public static final String REVIEW_SUBMITTED_QUEUE = "communication-service.review_submitted.q";
    public static final String SAFETY_REPORTED_QUEUE = "communication-service.safety_reported.q";
    public static final String CREDIT_SETTLED_QUEUE = "communication-service.credit_settled.q";
    public static final String CREDIT_LOW_BALANCE_QUEUE = "communication-service.credit_low_balance.q";
    public static final String CREDIT_GRANT_QUEUE = "communication-service.credit_grant_approved.q";
    public static final String CREDIT_REWARD_QUEUE = "communication-service.credit_reward_redeemed.q";
    public static final String CHAT_MESSAGE_SENT_QUEUE = "communication-service.chat_message_sent.q";
    public static final String MENTOR_APPROVED_QUEUE = "communication-service.mentor_approved.q";
    public static final String MENTOR_REJECTED_QUEUE = "communication-service.mentor_rejected.q";
    public static final String MENTORSHIP_STARTED_QUEUE = "communication-service.mentorship_started.q";
    public static final String BROADCAST_SCHEDULED_QUEUE = "communication-service.broadcast_scheduled.q";
    public static final String BROADCAST_REGISTERED_QUEUE = "communication-service.broadcast_registered.q";

    @Bean
    public TopicExchange educhainEventsExchange() {
        return new TopicExchange(EventTopics.EXCHANGE_EVENTS, true, false);
    }

    private Queue dlqQueue(String name) {
        return QueueBuilder.durable(name)
                .withArgument("x-dead-letter-exchange", EventTopics.EXCHANGE_EVENTS + ".dlx")
                .build();
    }

    @Bean public Queue commUserVerifiedQueue() { return dlqQueue(USER_VERIFIED_QUEUE); }
    @Bean public Queue commSkillLikedQueue() { return dlqQueue(SKILL_LIKED_QUEUE); }
    @Bean public Queue commSkillCommentedQueue() { return dlqQueue(SKILL_COMMENTED_QUEUE); }
    @Bean public Queue commExchangeRequestedQueue() { return dlqQueue(EXCHANGE_REQUESTED_QUEUE); }
    @Bean public Queue commExchangeAcceptedQueue() { return dlqQueue(EXCHANGE_ACCEPTED_QUEUE); }
    @Bean public Queue commExchangeCancelledQueue() { return dlqQueue(EXCHANGE_CANCELLED_QUEUE); }
    @Bean public Queue commScheduleConfirmedQueue() { return dlqQueue(SCHEDULE_CONFIRMED_QUEUE); }
    @Bean public Queue commScheduleReminderQueue() { return dlqQueue(SCHEDULE_REMINDER_QUEUE); }
    @Bean public Queue commSessionCompletedQueue() { return dlqQueue(SESSION_COMPLETED_QUEUE); }
    @Bean public Queue commSessionNoShowQueue() { return dlqQueue(SESSION_NO_SHOW_QUEUE); }
    @Bean public Queue commReviewSubmittedQueue() { return dlqQueue(REVIEW_SUBMITTED_QUEUE); }
    @Bean public Queue commSafetyReportedQueue() { return dlqQueue(SAFETY_REPORTED_QUEUE); }
    @Bean public Queue commCreditSettledQueue() { return dlqQueue(CREDIT_SETTLED_QUEUE); }
    @Bean public Queue commCreditLowBalanceQueue() { return dlqQueue(CREDIT_LOW_BALANCE_QUEUE); }
    @Bean public Queue commCreditGrantQueue() { return dlqQueue(CREDIT_GRANT_QUEUE); }
    @Bean public Queue commCreditRewardQueue() { return dlqQueue(CREDIT_REWARD_QUEUE); }
    @Bean public Queue commChatMessageSentQueue() { return dlqQueue(CHAT_MESSAGE_SENT_QUEUE); }
    @Bean public Queue commMentorApprovedQueue() { return dlqQueue(MENTOR_APPROVED_QUEUE); }
    @Bean public Queue commMentorRejectedQueue() { return dlqQueue(MENTOR_REJECTED_QUEUE); }
    @Bean public Queue commMentorshipStartedQueue() { return dlqQueue(MENTORSHIP_STARTED_QUEUE); }
    @Bean public Queue commBroadcastScheduledQueue() { return dlqQueue(BROADCAST_SCHEDULED_QUEUE); }
    @Bean public Queue commBroadcastRegisteredQueue() { return dlqQueue(BROADCAST_REGISTERED_QUEUE); }

    @Bean public Binding bindCommUserVerified(Queue commUserVerifiedQueue, TopicExchange ex) { return BindingBuilder.bind(commUserVerifiedQueue).to(ex).with(EventTopics.USER_VERIFIED); }
    @Bean public Binding bindCommSkillLiked(Queue commSkillLikedQueue, TopicExchange ex) { return BindingBuilder.bind(commSkillLikedQueue).to(ex).with(EventTopics.SKILL_OFFER_LIKED); }
    @Bean public Binding bindCommSkillCommented(Queue commSkillCommentedQueue, TopicExchange ex) { return BindingBuilder.bind(commSkillCommentedQueue).to(ex).with(EventTopics.SKILL_OFFER_COMMENTED); }
    @Bean public Binding bindCommExchangeRequested(Queue commExchangeRequestedQueue, TopicExchange ex) { return BindingBuilder.bind(commExchangeRequestedQueue).to(ex).with(EventTopics.EXCHANGE_REQUESTED); }
    @Bean public Binding bindCommExchangeAccepted(Queue commExchangeAcceptedQueue, TopicExchange ex) { return BindingBuilder.bind(commExchangeAcceptedQueue).to(ex).with(EventTopics.EXCHANGE_ACCEPTED); }
    @Bean public Binding bindCommExchangeCancelled(Queue commExchangeCancelledQueue, TopicExchange ex) { return BindingBuilder.bind(commExchangeCancelledQueue).to(ex).with(EventTopics.EXCHANGE_CANCELLED); }
    @Bean public Binding bindCommScheduleConfirmed(Queue commScheduleConfirmedQueue, TopicExchange ex) { return BindingBuilder.bind(commScheduleConfirmedQueue).to(ex).with(EventTopics.SCHEDULE_SLOT_CONFIRMED); }
    @Bean public Binding bindCommScheduleReminder(Queue commScheduleReminderQueue, TopicExchange ex) { return BindingBuilder.bind(commScheduleReminderQueue).to(ex).with(EventTopics.SCHEDULE_REMINDER_DUE); }
    @Bean public Binding bindCommSessionCompleted(Queue commSessionCompletedQueue, TopicExchange ex) { return BindingBuilder.bind(commSessionCompletedQueue).to(ex).with(EventTopics.SESSION_COMPLETED); }
    @Bean public Binding bindCommSessionNoShow(Queue commSessionNoShowQueue, TopicExchange ex) { return BindingBuilder.bind(commSessionNoShowQueue).to(ex).with(EventTopics.SESSION_NO_SHOW); }
    @Bean public Binding bindCommReviewSubmitted(Queue commReviewSubmittedQueue, TopicExchange ex) { return BindingBuilder.bind(commReviewSubmittedQueue).to(ex).with(EventTopics.REVIEW_SUBMITTED); }
    @Bean public Binding bindCommSafetyReported(Queue commSafetyReportedQueue, TopicExchange ex) { return BindingBuilder.bind(commSafetyReportedQueue).to(ex).with(EventTopics.SESSION_SAFETY_REPORTED); }
    @Bean public Binding bindCommCreditSettled(Queue commCreditSettledQueue, TopicExchange ex) { return BindingBuilder.bind(commCreditSettledQueue).to(ex).with(EventTopics.CREDIT_SETTLED); }
    @Bean public Binding bindCommCreditLowBalance(Queue commCreditLowBalanceQueue, TopicExchange ex) { return BindingBuilder.bind(commCreditLowBalanceQueue).to(ex).with(EventTopics.CREDIT_LOW_BALANCE); }
    @Bean public Binding bindCommCreditGrant(Queue commCreditGrantQueue, TopicExchange ex) { return BindingBuilder.bind(commCreditGrantQueue).to(ex).with(EventTopics.CREDIT_FACULTY_GRANT_APPROVED); }
    @Bean public Binding bindCommCreditReward(Queue commCreditRewardQueue, TopicExchange ex) { return BindingBuilder.bind(commCreditRewardQueue).to(ex).with(EventTopics.CREDIT_REWARD_REDEEMED); }
    @Bean public Binding bindCommChatMessageSent(Queue commChatMessageSentQueue, TopicExchange ex) { return BindingBuilder.bind(commChatMessageSentQueue).to(ex).with(EventTopics.CHAT_MESSAGE_SENT); }
    @Bean public Binding bindCommMentorApproved(Queue commMentorApprovedQueue, TopicExchange ex) { return BindingBuilder.bind(commMentorApprovedQueue).to(ex).with(EventTopics.MENTOR_APPLICATION_APPROVED); }
    @Bean public Binding bindCommMentorRejected(Queue commMentorRejectedQueue, TopicExchange ex) { return BindingBuilder.bind(commMentorRejectedQueue).to(ex).with(EventTopics.MENTOR_APPLICATION_REJECTED); }
    @Bean public Binding bindCommMentorshipStarted(Queue commMentorshipStartedQueue, TopicExchange ex) { return BindingBuilder.bind(commMentorshipStartedQueue).to(ex).with(EventTopics.MENTORSHIP_STARTED); }
    @Bean public Binding bindCommBroadcastScheduled(Queue commBroadcastScheduledQueue, TopicExchange ex) { return BindingBuilder.bind(commBroadcastScheduledQueue).to(ex).with(EventTopics.MENTORSHIP_BROADCAST_SCHEDULED); }
    @Bean public Binding bindCommBroadcastRegistered(Queue commBroadcastRegisteredQueue, TopicExchange ex) { return BindingBuilder.bind(commBroadcastRegisteredQueue).to(ex).with(EventTopics.MENTORSHIP_BROADCAST_REGISTERED); }
}
