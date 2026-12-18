package com.educhain.credit.entity;

/**
 * Immutable ledger entry categories defined in Master Spec Section 11.7 & Updated Feature Plan Section 2.6.
 */
public enum LedgerEntryType {
    WELCOME_BONUS,
    ESCROW_HOLD,
    ESCROW_RELEASE,
    TEACH_EARN,
    LEARN_SPEND,
    QUALITY_BONUS,
    PENALTY,
    DECAY,
    ADMIN_ADJUST,
    REFUND,
    FACULTY_CREDIT_GRANT,
    REWARD_REDEEM
}
