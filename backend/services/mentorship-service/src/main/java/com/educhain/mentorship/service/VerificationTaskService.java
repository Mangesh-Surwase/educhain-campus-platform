package com.educhain.mentorship.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.mentorship.domain.VerificationTaskOutcome;
import com.educhain.mentorship.dto.CreateVerificationTaskRequest;
import com.educhain.mentorship.dto.DecideVerificationTaskRequest;
import com.educhain.mentorship.dto.SubmitVerificationTaskRequest;
import com.educhain.mentorship.dto.VerificationTaskDto;
import com.educhain.mentorship.entity.VerificationTask;
import com.educhain.mentorship.repository.MentorProfileRepository;
import com.educhain.mentorship.repository.VerificationTaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Manages practical verification tasks assigned by mentors during skill verification review.
 */
@Service
@RequiredArgsConstructor
public class VerificationTaskService {

    private static final int VERIFICATION_POINTS = 10;

    private final VerificationTaskRepository taskRepository;
    private final MentorProfileRepository profileRepository;

    @Transactional
    public VerificationTaskDto assignTask(Long verificationId, Long mentorId, CreateVerificationTaskRequest request) {
        if (!profileRepository.existsById(mentorId)) {
            throw new BusinessException(ErrorCode.MENTOR_NOT_APPROVED, "Approved mentor profile required");
        }
        Instant now = Instant.now();
        VerificationTask task = new VerificationTask();
        task.setVerificationId(verificationId);
        task.setMentorId(mentorId);
        task.setTaskDescription(request.taskDescription().trim());
        task.setDueAt(request.dueAt());
        task.setOutcome(VerificationTaskOutcome.ASSIGNED);
        task.setCreatedAt(now);
        task.setUpdatedAt(now);
        return toDto(taskRepository.save(task));
    }

    @Transactional(readOnly = true)
    public List<VerificationTaskDto> listTasks(Long verificationId) {
        return taskRepository.findByVerificationIdOrderByCreatedAtDesc(verificationId).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public VerificationTaskDto submitTask(Long verificationId, Long taskId, SubmitVerificationTaskRequest request) {
        VerificationTask task = requireTaskForVerification(verificationId, taskId);
        if (task.getOutcome() == VerificationTaskOutcome.PASSED) {
            throw new BusinessException(ErrorCode.CONFLICT, "Verification task has already passed");
        }
        task.setSubmissionUrl(request.submissionUrl().trim());
        task.setOutcome(VerificationTaskOutcome.SUBMITTED);
        task.setUpdatedAt(Instant.now());
        return toDto(taskRepository.save(task));
    }

    @Transactional
    public VerificationTaskDto decideTask(Long verificationId, Long taskId, Long mentorId, DecideVerificationTaskRequest request) {
        VerificationTask task = requireTaskForVerification(verificationId, taskId);
        if (!task.getMentorId().equals(mentorId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "Only the assigning mentor can grade this verification task");
        }
        if (request.outcome() != VerificationTaskOutcome.PASSED && request.outcome() != VerificationTaskOutcome.NEEDS_WORK) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Outcome must be PASSED or NEEDS_WORK");
        }
        VerificationTaskOutcome previous = task.getOutcome();
        Instant now = Instant.now();
        task.setOutcome(request.outcome());
        task.setUpdatedAt(now);
        VerificationTask saved = taskRepository.save(task);

        if (previous != VerificationTaskOutcome.PASSED && request.outcome() == VerificationTaskOutcome.PASSED) {
            profileRepository.findById(mentorId).ifPresent(profile -> {
                profile.setVerificationsCompleted(profile.getVerificationsCompleted() + 1);
                profile.setMentorPoints(profile.getMentorPoints() + VERIFICATION_POINTS);
                profile.setUpdatedAt(now);
                profileRepository.save(profile);
            });
        }
        return toDto(saved);
    }

    private VerificationTask requireTaskForVerification(Long verificationId, Long taskId) {
        VerificationTask task = taskRepository.findById(taskId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Verification task not found"));
        if (!task.getVerificationId().equals(verificationId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "Task does not belong to this verification request");
        }
        return task;
    }

    private VerificationTaskDto toDto(VerificationTask task) {
        return new VerificationTaskDto(
                task.getId(),
                task.getVerificationId(),
                task.getMentorId(),
                task.getTaskDescription(),
                task.getDueAt(),
                task.getSubmissionUrl(),
                task.getOutcome(),
                task.getCreatedAt(),
                task.getUpdatedAt()
        );
    }
}
