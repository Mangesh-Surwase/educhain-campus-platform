package com.educhain.session.config;

import com.educhain.common.events.model.EventTopics;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ exchange and durable queues for {@code session-service}.
 */
@Configuration
public class RabbitConfig {

    public static final String SLOT_CONFIRMED_QUEUE = "session-service.schedule_slot_confirmed.q";
    public static final String SCHEDULE_RESCHEDULED_QUEUE = "session-service.schedule_rescheduled.q";
    public static final String SCHEDULE_CANCELLED_QUEUE = "session-service.schedule_cancelled.q";
    public static final String USER_SUSPENDED_QUEUE = "session-service.user_suspended.q";

    @Bean
    public TopicExchange educhainEventsExchange() {
        return new TopicExchange(EventTopics.EXCHANGE_EVENTS, true, false);
    }

    @Bean
    public Queue sessionSlotConfirmedQueue() {
        return QueueBuilder.durable(SLOT_CONFIRMED_QUEUE)
                .withArgument("x-dead-letter-exchange", EventTopics.EXCHANGE_EVENTS + ".dlx")
                .build();
    }

    @Bean
    public Queue sessionScheduleRescheduledQueue() {
        return QueueBuilder.durable(SCHEDULE_RESCHEDULED_QUEUE)
                .withArgument("x-dead-letter-exchange", EventTopics.EXCHANGE_EVENTS + ".dlx")
                .build();
    }

    @Bean
    public Queue sessionScheduleCancelledQueue() {
        return QueueBuilder.durable(SCHEDULE_CANCELLED_QUEUE)
                .withArgument("x-dead-letter-exchange", EventTopics.EXCHANGE_EVENTS + ".dlx")
                .build();
    }

    @Bean
    public Queue sessionUserSuspendedQueue() {
        return QueueBuilder.durable(USER_SUSPENDED_QUEUE)
                .withArgument("x-dead-letter-exchange", EventTopics.EXCHANGE_EVENTS + ".dlx")
                .build();
    }

    @Bean
    public Binding bindSessionSlotConfirmed(Queue sessionSlotConfirmedQueue, TopicExchange educhainEventsExchange) {
        return BindingBuilder.bind(sessionSlotConfirmedQueue)
                .to(educhainEventsExchange)
                .with(EventTopics.SCHEDULE_SLOT_CONFIRMED);
    }

    @Bean
    public Binding bindSessionScheduleRescheduled(
            Queue sessionScheduleRescheduledQueue,
            TopicExchange educhainEventsExchange
    ) {
        return BindingBuilder.bind(sessionScheduleRescheduledQueue)
                .to(educhainEventsExchange)
                .with(EventTopics.SCHEDULE_RESCHEDULED);
    }

    @Bean
    public Binding bindSessionScheduleCancelled(
            Queue sessionScheduleCancelledQueue,
            TopicExchange educhainEventsExchange
    ) {
        return BindingBuilder.bind(sessionScheduleCancelledQueue)
                .to(educhainEventsExchange)
                .with(EventTopics.SCHEDULE_CANCELLED);
    }

    @Bean
    public Binding bindSessionUserSuspended(Queue sessionUserSuspendedQueue, TopicExchange educhainEventsExchange) {
        return BindingBuilder.bind(sessionUserSuspendedQueue)
                .to(educhainEventsExchange)
                .with(EventTopics.USER_SUSPENDED);
    }
}
