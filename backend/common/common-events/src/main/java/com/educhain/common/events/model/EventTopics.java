package com.educhain.common.events.model;

/**
 * Shared RabbitMQ exchange and topic routing key constants (Section 10.13 + Updated Feature Plan).
 */
public final class EventTopics {

    public static final String EXCHANGE_EVENTS = "educhain.events";

    // Auth
    public static final String USER_REGISTERED = "user.registered";
    public static final String USER_VERIFIED = "user.verified";
    public static final String USER_SUSPENDED = "user.suspended";

    // User & Skill
    public static final String PROFILE_UPDATED = "profile.updated";
    public static final String AVAILABILITY_UPDATED = "availability.updated";
    public static final String SKILL_OFFER_CREATED = "skill.offer_created";
    public static final String SKILL_OFFER_UPDATED = "skill.offer_updated";
    public static final String SKILL_OFFER_LIKED = "skill.offer_liked";
    public static final String SKILL_OFFER_COMMENTED = "skill.offer_commented";
    public static final String SKILL_NEED_CREATED = "skill.need_created";
    public static final String SKILL_VERIFIED = "skill.verified";

    // Exchange & Scheduling
    public static final String EXCHANGE_REQUESTED = "exchange.requested";
    public static final String EXCHANGE_ACCEPTED = "exchange.accepted";
    public static final String EXCHANGE_DECLINED = "exchange.declined";
    public static final String EXCHANGE_EXPIRED = "exchange.expired";
    public static final String EXCHANGE_CANCELLED = "exchange.cancelled";
    public static final String SCHEDULE_SLOT_CONFIRMED = "schedule.slot_confirmed";
    public static final String SCHEDULE_RESCHEDULED = "schedule.rescheduled";
    public static final String SCHEDULE_CANCELLED = "schedule.cancelled";
    public static final String SCHEDULE_REMINDER_DUE = "schedule.reminder_due";

    // Session & Review
    public static final String SESSION_STARTED = "session.started";
    public static final String SESSION_COMPLETED = "session.completed";
    public static final String SESSION_NO_SHOW = "session.no_show";
    public static final String SESSION_DISPUTED = "session.disputed";
    public static final String SESSION_SAFETY_REPORTED = "session.safety_reported";
    public static final String REVIEW_SUBMITTED = "review.submitted";
    public static final String REPUTATION_UPDATED = "reputation.updated";

    // Credit
    public static final String CREDIT_ESCROW_HELD = "credit.escrow_held";
    public static final String CREDIT_SETTLED = "credit.settled";
    public static final String CREDIT_REFUNDED = "credit.refunded";
    public static final String CREDIT_LOW_BALANCE = "credit.low_balance";
    public static final String CREDIT_FACULTY_GRANT_APPROVED = "credit.faculty_grant_approved";
    public static final String CREDIT_REWARD_REDEEMED = "credit.reward_redeemed";

    // Mentorship & Broadcasts
    public static final String MENTOR_APPLICATION_SUBMITTED = "mentor.application_submitted";
    public static final String MENTOR_APPLICATION_APPROVED = "mentor.application_approved";
    public static final String MENTOR_APPLICATION_REJECTED = "mentor.application_rejected";
    public static final String MENTORSHIP_STARTED = "mentorship.started";
    public static final String MENTORSHIP_COMPLETED = "mentorship.completed";
    public static final String MENTORSHIP_CHECK_IN_DUE = "mentorship.check_in_due";
    public static final String MENTORSHIP_OFFICE_HOUR_BOOKED = "mentorship.office_hour_booked";
    public static final String MENTORSHIP_BROADCAST_SCHEDULED = "mentorship.broadcast_scheduled";
    public static final String MENTORSHIP_BROADCAST_REGISTERED = "mentorship.broadcast_registered";
    public static final String MENTORSHIP_BROADCAST_CANCELLED = "mentorship.broadcast_cancelled";

    // Communication & Admin
    public static final String CHAT_MESSAGE_SENT = "chat.message_sent";
    public static final String ADMIN_USER_SUSPENDED = "admin.user_suspended";
    public static final String ADMIN_ANNOUNCEMENT = "admin.announcement";
    public static final String ADMIN_URGENT_SAFETY_ALERT = "admin.urgent_safety_alert";
    public static final String REPORT_ACTION_TAKEN = "report.action_taken";

    private EventTopics() {
    }
}
