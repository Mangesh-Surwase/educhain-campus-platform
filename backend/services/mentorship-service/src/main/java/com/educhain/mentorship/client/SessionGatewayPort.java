package com.educhain.mentorship.client;

import java.time.Instant;
import java.util.Optional;

public interface SessionGatewayPort {

    Optional<Long> provisionBroadcastRoom(Long hostId, String title, Instant scheduledStart, int durationMinutes, int maxCapacity);

    void addBroadcastParticipant(Long sessionId, Long studentId);

    void removeBroadcastParticipant(Long sessionId, Long studentId);

    void cancelSession(Long sessionId);

    Optional<Long> provisionOfficeHourRoom(Long mentorId, Long studentId, Instant scheduledStart, Instant scheduledEnd, String topic);
}
