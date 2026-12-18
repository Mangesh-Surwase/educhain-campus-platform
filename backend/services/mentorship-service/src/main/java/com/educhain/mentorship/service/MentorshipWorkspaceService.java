package com.educhain.mentorship.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.mentorship.client.UserGatewayPort;
import com.educhain.mentorship.domain.ActionItemStatus;
import com.educhain.mentorship.domain.GoalStatus;
import com.educhain.mentorship.domain.MentorshipStatus;
import com.educhain.mentorship.domain.NoteType;
import com.educhain.mentorship.domain.NoteVisibility;
import com.educhain.mentorship.dto.ActionItemDto;
import com.educhain.mentorship.dto.CheckInDto;
import com.educhain.mentorship.dto.CompleteMentorshipRequest;
import com.educhain.mentorship.dto.CreateActionItemRequest;
import com.educhain.mentorship.dto.CreateCheckInRequest;
import com.educhain.mentorship.dto.CreateGoalRequest;
import com.educhain.mentorship.dto.CreateMentorNoteRequest;
import com.educhain.mentorship.dto.CreateMilestoneRequest;
import com.educhain.mentorship.dto.GoalDto;
import com.educhain.mentorship.dto.MentorNoteDto;
import com.educhain.mentorship.dto.MentorshipSummaryDto;
import com.educhain.mentorship.dto.MentorshipWorkspaceDto;
import com.educhain.mentorship.dto.MilestoneDto;
import com.educhain.mentorship.dto.UpdateActionItemStatusRequest;
import com.educhain.mentorship.entity.ActionItem;
import com.educhain.mentorship.entity.CheckIn;
import com.educhain.mentorship.entity.Goal;
import com.educhain.mentorship.entity.MentorNote;
import com.educhain.mentorship.entity.Mentorship;
import com.educhain.mentorship.entity.Milestone;
import com.educhain.mentorship.repository.ActionItemRepository;
import com.educhain.mentorship.repository.CheckInRepository;
import com.educhain.mentorship.repository.GoalRepository;
import com.educhain.mentorship.repository.MentorNoteRepository;
import com.educhain.mentorship.repository.MentorProfileRepository;
import com.educhain.mentorship.repository.MentorshipRepository;
import com.educhain.mentorship.repository.MilestoneRepository;
import com.educhain.mentorship.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Manages 1:1 mentorship workspaces: goals, milestones, weekly check-ins, action items, notes, and completion.
 */
@Service
@RequiredArgsConstructor
public class MentorshipWorkspaceService {

    private static final int MENTORSHIP_COMPLETION_POINTS = 25;

    private final MentorshipRepository mentorshipRepository;
    private final MentorProfileRepository profileRepository;
    private final GoalRepository goalRepository;
    private final MilestoneRepository milestoneRepository;
    private final CheckInRepository checkInRepository;
    private final ActionItemRepository actionItemRepository;
    private final MentorNoteRepository noteRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventFactory outboxEventFactory;
    private final UserGatewayPort userGateway;

    /**
     * Lists all mentorships where the caller is mentor or mentee.
     */
    @Transactional(readOnly = true)
    public List<MentorshipSummaryDto> listMyMentorships(Long userId) {
        return mentorshipRepository.findByMentorIdOrMenteeIdOrderByStartedAtDesc(userId, userId).stream()
                .map(this::toSummary)
                .toList();
    }

    /**
     * Returns full workspace state for a mentorship participant (filtering private notes from mentees).
     */
    @Transactional(readOnly = true)
    public MentorshipWorkspaceDto getWorkspace(Long mentorshipId, Long userId) {
        Mentorship mentorship = requireParticipant(mentorshipId, userId);

        List<Goal> goals = goalRepository.findByMentorshipIdOrderByCreatedAtAsc(mentorshipId);
        List<Long> goalIds = goals.stream().map(Goal::getId).toList();
        Map<Long, List<MilestoneDto>> milestonesByGoal = goalIds.isEmpty()
                ? Collections.emptyMap()
                : milestoneRepository.findByGoalIdInOrderByCreatedAtAsc(goalIds).stream()
                        .map(this::toMilestoneDto)
                        .collect(Collectors.groupingBy(MilestoneDto::goalId));

        List<GoalDto> goalDtos = goals.stream()
                .map(g -> new GoalDto(
                        g.getId(),
                        g.getMentorshipId(),
                        g.getTitle(),
                        g.getDescription(),
                        g.getTargetDate(),
                        g.getStatus(),
                        g.getCreatedAt(),
                        milestonesByGoal.getOrDefault(g.getId(), List.of())
                ))
                .toList();

        List<CheckInDto> checkIns = checkInRepository.findByMentorshipIdOrderByWeekNoDescCreatedAtDesc(mentorshipId).stream()
                .map(this::toCheckInDto)
                .toList();

        List<ActionItemDto> actionItems = actionItemRepository.findByMentorshipIdOrderByCreatedAtDesc(mentorshipId).stream()
                .map(this::toActionItemDto)
                .toList();

        boolean isMentor = mentorship.getMentorId().equals(userId);
        List<MentorNoteDto> notes = noteRepository.findByMentorshipIdOrderByCreatedAtDesc(mentorshipId).stream()
                .filter(n -> isMentor || n.getVisibility() == NoteVisibility.SHARED)
                .map(this::toNoteDto)
                .toList();

        return new MentorshipWorkspaceDto(toSummary(mentorship), goalDtos, checkIns, actionItems, notes);
    }

    @Transactional
    public GoalDto addGoal(Long mentorshipId, Long userId, CreateGoalRequest request) {
        Mentorship mentorship = requireActiveParticipant(mentorshipId, userId);
        Goal goal = new Goal();
        goal.setMentorshipId(mentorship.getId());
        goal.setTitle(request.title().trim());
        goal.setDescription(request.description() != null ? request.description().trim() : null);
        goal.setTargetDate(request.targetDate());
        goal.setStatus(GoalStatus.ACTIVE);
        goal.setCreatedAt(Instant.now());
        Goal saved = goalRepository.save(goal);
        return new GoalDto(saved.getId(), saved.getMentorshipId(), saved.getTitle(), saved.getDescription(),
                saved.getTargetDate(), saved.getStatus(), saved.getCreatedAt(), List.of());
    }

    @Transactional
    public MilestoneDto addMilestone(Long mentorshipId, Long userId, CreateMilestoneRequest request) {
        requireActiveParticipant(mentorshipId, userId);
        Goal goal = goalRepository.findById(request.goalId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Goal not found"));
        if (!goal.getMentorshipId().equals(mentorshipId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "Goal does not belong to this mentorship");
        }
        Milestone milestone = new Milestone();
        milestone.setGoalId(goal.getId());
        milestone.setTitle(request.title().trim());
        milestone.setDueDate(request.dueDate());
        milestone.setCreatedAt(Instant.now());
        return toMilestoneDto(milestoneRepository.save(milestone));
    }

    @Transactional
    public MilestoneDto completeMilestone(Long milestoneId, Long userId) {
        Milestone milestone = milestoneRepository.findById(milestoneId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Milestone not found"));
        Goal goal = goalRepository.findById(milestone.getGoalId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Goal not found"));
        requireActiveParticipant(goal.getMentorshipId(), userId);
        if (milestone.getCompletedAt() == null) {
            milestone.setCompletedAt(Instant.now());
            milestone = milestoneRepository.save(milestone);
        }
        return toMilestoneDto(milestone);
    }

    @Transactional
    public CheckInDto addCheckIn(Long mentorshipId, Long userId, CreateCheckInRequest request) {
        requireActiveParticipant(mentorshipId, userId);
        CheckIn checkIn = new CheckIn();
        checkIn.setMentorshipId(mentorshipId);
        checkIn.setAuthorId(userId);
        checkIn.setWeekNo(request.weekNo());
        checkIn.setMood(request.mood());
        checkIn.setProgressText(request.progressText().trim());
        checkIn.setBlockers(request.blockers() != null ? request.blockers().trim() : null);
        checkIn.setMentorFeedback(request.mentorFeedback() != null ? request.mentorFeedback().trim() : null);
        checkIn.setCreatedAt(Instant.now());
        return toCheckInDto(checkInRepository.save(checkIn));
    }

    @Transactional
    public ActionItemDto addActionItem(Long mentorshipId, Long userId, CreateActionItemRequest request) {
        Mentorship mentorship = requireActiveParticipant(mentorshipId, userId);
        ActionItem item = new ActionItem();
        item.setMentorshipId(mentorshipId);
        item.setTitle(request.title().trim());
        item.setAssignedTo(request.assignedTo() != null ? request.assignedTo() : mentorship.getMenteeId());
        item.setDueDate(request.dueDate());
        item.setStatus(ActionItemStatus.OPEN);
        item.setCreatedAt(Instant.now());
        return toActionItemDto(actionItemRepository.save(item));
    }

    @Transactional
    public ActionItemDto updateActionItemStatus(Long itemId, Long userId, UpdateActionItemStatusRequest request) {
        ActionItem item = actionItemRepository.findById(itemId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Action item not found"));
        requireActiveParticipant(item.getMentorshipId(), userId);
        item.setStatus(request.status());
        return toActionItemDto(actionItemRepository.save(item));
    }

    @Transactional
    public MentorNoteDto addNote(Long mentorshipId, Long userId, CreateMentorNoteRequest request) {
        Mentorship mentorship = requireParticipant(mentorshipId, userId);
        NoteVisibility visibility = request.visibility() != null ? request.visibility() : NoteVisibility.SHARED;
        if (visibility == NoteVisibility.MENTOR_PRIVATE && !mentorship.getMentorId().equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "Only the mentor can create private mentor notes");
        }
        MentorNote note = new MentorNote();
        note.setMentorshipId(mentorshipId);
        note.setAuthorId(userId);
        note.setContent(request.content().trim());
        note.setVisibility(visibility);
        note.setNoteType(request.noteType() != null ? request.noteType() : NoteType.GENERAL);
        note.setCreatedAt(Instant.now());
        return toNoteDto(noteRepository.save(note));
    }

    /**
     * Completes an active mentorship (mentor only), enforces at least one goal, awards mentor points, and emits {@code mentorship.completed}.
     */
    @Transactional
    public MentorshipSummaryDto completeMentorship(Long mentorshipId, Long mentorId, CompleteMentorshipRequest request) {
        Mentorship mentorship = mentorshipRepository.findById(mentorshipId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Mentorship not found"));
        if (!mentorship.getMentorId().equals(mentorId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "Only the assigned mentor can complete this mentorship");
        }
        if (mentorship.getStatus() != MentorshipStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.CONFLICT, "Mentorship is not active");
        }
        if (goalRepository.countByMentorshipId(mentorshipId) < 1) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "At least one goal is required before completing a mentorship");
        }

        Instant now = Instant.now();
        mentorship.setStatus(MentorshipStatus.COMPLETED);
        mentorship.setEndedAt(now);
        mentorship.setOutcomeSummary(request.outcomeSummary().trim());
        Mentorship saved = mentorshipRepository.save(mentorship);

        profileRepository.findById(mentorId).ifPresent(profile -> {
            profile.setMentorPoints(profile.getMentorPoints() + MENTORSHIP_COMPLETION_POINTS);
            profile.setUpdatedAt(now);
            profileRepository.save(profile);
        });

        outboxEventRepository.save(outboxEventFactory.create(
                "Mentorship",
                String.valueOf(saved.getId()),
                EventTopics.MENTORSHIP_COMPLETED,
                "mentorship-service",
                Map.of(
                        "mentorshipId", saved.getId(),
                        "mentorId", saved.getMentorId(),
                        "menteeId", saved.getMenteeId(),
                        "outcomeSummary", saved.getOutcomeSummary()
                )
        ));

        return toSummary(saved);
    }

    private Mentorship requireParticipant(Long mentorshipId, Long userId) {
        Mentorship mentorship = mentorshipRepository.findById(mentorshipId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Mentorship not found"));
        if (!mentorship.getMentorId().equals(userId) && !mentorship.getMenteeId().equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "Only mentorship participants may access this workspace");
        }
        return mentorship;
    }

    private Mentorship requireActiveParticipant(Long mentorshipId, Long userId) {
        Mentorship mentorship = requireParticipant(mentorshipId, userId);
        if (mentorship.getStatus() != MentorshipStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.CONFLICT, "Mentorship is no longer active");
        }
        return mentorship;
    }

    private MentorshipSummaryDto toSummary(Mentorship m) {
        return new MentorshipSummaryDto(
                m.getId(),
                m.getMentorId(),
                resolveName(m.getMentorId(), "Senior Mentor"),
                m.getMenteeId(),
                resolveName(m.getMenteeId(), "Campus Student"),
                m.getStatus(),
                m.getStartedAt(),
                m.getEndedAt(),
                m.getOutcomeSummary()
        );
    }

    private String resolveName(Long userId, String fallback) {
        return userGateway.getUserSummary(userId)
                .map(UserGatewayPort.UserSummary::fullName)
                .filter(name -> !name.isBlank())
                .orElse(fallback);
    }

    private MilestoneDto toMilestoneDto(Milestone m) {
        return new MilestoneDto(m.getId(), m.getGoalId(), m.getTitle(), m.getDueDate(), m.getCompletedAt(), m.getCreatedAt());
    }

    private CheckInDto toCheckInDto(CheckIn c) {
        return new CheckInDto(c.getId(), c.getMentorshipId(), c.getAuthorId(), c.getWeekNo(), c.getMood(),
                c.getProgressText(), c.getBlockers(), c.getMentorFeedback(), c.getCreatedAt());
    }

    private ActionItemDto toActionItemDto(ActionItem a) {
        return new ActionItemDto(a.getId(), a.getMentorshipId(), a.getTitle(), a.getAssignedTo(),
                a.getDueDate(), a.getStatus(), a.getCreatedAt());
    }

    private MentorNoteDto toNoteDto(MentorNote n) {
        return new MentorNoteDto(n.getId(), n.getMentorshipId(), n.getAuthorId(), n.getContent(),
                n.getVisibility(), n.getNoteType(), n.getCreatedAt());
    }
}
