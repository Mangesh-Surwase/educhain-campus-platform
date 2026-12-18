package com.educhain.exchange.event;

import com.educhain.common.events.model.EventEnvelope;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.common.events.outbox.ProcessedEvent;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.exchange.config.RabbitConfig;
import com.educhain.exchange.entity.Booking;
import com.educhain.exchange.entity.BookingStatus;
import com.educhain.exchange.entity.ExchangeRequest;
import com.educhain.exchange.entity.ExchangeStatus;
import com.educhain.exchange.entity.ExchangeStatusHistory;
import com.educhain.exchange.repository.BookingRepository;
import com.educhain.exchange.repository.ExchangeRequestRepository;
import com.educhain.exchange.repository.ExchangeStatusHistoryRepository;
import com.educhain.exchange.repository.OutboxEventRepository;
import com.educhain.exchange.repository.ProcessedEventRepository;
import com.educhain.exchange.service.SchedulingService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

/**
 * Idempotent RabbitMQ consumers for availability changes, mentorship office hours, and user suspensions.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExchangeEventListener {

    private static final String CONSUMER_NAME = "exchange-service";

    private final ProcessedEventRepository processedEventRepository;
    private final ExchangeRequestRepository requestRepository;
    private final BookingRepository bookingRepository;
    private final ExchangeStatusHistoryRepository historyRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventFactory outboxEventFactory;
    private final SchedulingService schedulingService;
    private final ObjectMapper objectMapper;

    public record OfficeHourBookedPayload(
            Long requestId,
            Long mentorId,
            Long studentId,
            Instant startAt,
            Instant endAt
    ) {
    }

    @RabbitListener(queues = RabbitConfig.AVAILABILITY_UPDATED_QUEUE)
    @Transactional
    public void onAvailabilityUpdated(String rawMessage) {
        try {
            EventEnvelope<Map<String, Object>> envelope =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (processedEventRepository.existsById(envelope.eventId())) {
                return;
            }
            log.debug("Received availability.updated event {} (live free-slot lookups query user-service directly)",
                    envelope.eventId());
            processedEventRepository.save(ProcessedEvent.of(envelope.eventId(), CONSUMER_NAME));
        } catch (Exception ex) {
            log.error("Failed processing availability.updated event", ex);
            throw new IllegalStateException("Event processing failed", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.OFFICE_HOUR_BOOKED_QUEUE)
    @Transactional
    public void onOfficeHourBooked(String rawMessage) {
        try {
            EventEnvelope<OfficeHourBookedPayload> envelope =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (processedEventRepository.existsById(envelope.eventId())) {
                return;
            }
            OfficeHourBookedPayload payload = envelope.payload();
            if (payload != null
                    && payload.requestId() != null
                    && payload.mentorId() != null
                    && payload.studentId() != null
                    && payload.startAt() != null
                    && payload.endAt() != null) {
                schedulingService.createOfficeHourBookingIfAbsent(
                        payload.requestId(),
                        payload.mentorId(),
                        payload.studentId(),
                        payload.startAt(),
                        payload.endAt()
                );
            }
            processedEventRepository.save(ProcessedEvent.of(envelope.eventId(), CONSUMER_NAME));
        } catch (Exception ex) {
            log.error("Failed processing mentorship.office_hour_booked event", ex);
            throw new IllegalStateException("Event processing failed", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.USER_SUSPENDED_QUEUE)
    @Transactional
    public void onUserSuspended(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.UserSuspendedPayload> envelope =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (processedEventRepository.existsById(envelope.eventId())) {
                return;
            }
            DomainPayloads.UserSuspendedPayload payload = envelope.payload();
            if (payload != null && payload.userId() != null) {
                Instant now = Instant.now();
                List<ExchangeRequest> active = requestRepository.findByRequesterIdOrProviderIdAndStatusIn(
                        payload.userId(),
                        payload.userId(),
                        EnumSet.of(ExchangeStatus.PENDING, ExchangeStatus.ACCEPTED)
                );
                for (ExchangeRequest req : active) {
                    ExchangeStatus prev = req.getStatus();
                    req.setStatus(ExchangeStatus.CANCELLED);
                    req.setUpdatedAt(now);
                    requestRepository.save(req);

                    ExchangeStatusHistory hist = new ExchangeStatusHistory();
                    hist.setRequestId(req.getId());
                    hist.setFromStatus(prev);
                    hist.setToStatus(ExchangeStatus.CANCELLED);
                    hist.setReason("Cancelled due to account suspension");
                    hist.setCreatedAt(now);
                    historyRepository.save(hist);

                    outboxEventRepository.save(outboxEventFactory.create(
                            "ExchangeRequest", String.valueOf(req.getId()),
                            EventTopics.EXCHANGE_CANCELLED, CONSUMER_NAME,
                            Map.of(
                                    "requestId", req.getId(),
                                    "requesterId", req.getRequesterId(),
                                    "providerId", req.getProviderId(),
                                    "previousStatus", prev.name(),
                                    "lateCancellation", false
                            )));
                }
            }
            processedEventRepository.save(ProcessedEvent.of(envelope.eventId(), CONSUMER_NAME));
        } catch (Exception ex) {
            log.error("Failed processing user.suspended event", ex);
            throw new IllegalStateException("Event processing failed", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.SESSION_COMPLETED_QUEUE)
    @Transactional
    public void onSessionCompleted(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.SessionCompletedPayload> envelope =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (processedEventRepository.existsById(envelope.eventId())) {
                return;
            }
            DomainPayloads.SessionCompletedPayload payload = envelope.payload();
            if (payload != null && payload.requestId() != null) {
                Instant now = Instant.now();
                requestRepository.findById(payload.requestId()).ifPresent(req -> {
                    if (req.getStatus() == ExchangeStatus.SCHEDULED) {
                        req.setStatus(ExchangeStatus.COMPLETED);
                        req.setUpdatedAt(now);
                        requestRepository.save(req);

                        ExchangeStatusHistory hist = new ExchangeStatusHistory();
                        hist.setRequestId(req.getId());
                        hist.setFromStatus(ExchangeStatus.SCHEDULED);
                        hist.setToStatus(ExchangeStatus.COMPLETED);
                        hist.setReason("Session #" + payload.sessionId() + " completed");
                        hist.setCreatedAt(now);
                        historyRepository.save(hist);
                    }
                    bookingRepository.findByRequestIdAndStatus(req.getId(), BookingStatus.CONFIRMED)
                            .ifPresent(booking -> {
                                booking.setStatus(BookingStatus.COMPLETED);
                                booking.setUpdatedAt(now);
                                bookingRepository.save(booking);
                            });
                });
            }
            processedEventRepository.save(ProcessedEvent.of(envelope.eventId(), CONSUMER_NAME));
        } catch (Exception ex) {
            log.error("Failed processing session.completed event", ex);
            throw new IllegalStateException("Event processing failed", ex);
        }
    }
}
