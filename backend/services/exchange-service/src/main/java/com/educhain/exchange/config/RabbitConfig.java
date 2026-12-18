package com.educhain.exchange.config;

import com.educhain.common.events.model.EventTopics;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ exchange and consumer queues for {@code exchange-service}.
 */
@Configuration
public class RabbitConfig {

    public static final String AVAILABILITY_UPDATED_QUEUE = "exchange-service.availability_updated.q";
    public static final String OFFICE_HOUR_BOOKED_QUEUE = "exchange-service.office_hour_booked.q";
    public static final String USER_SUSPENDED_QUEUE = "exchange-service.user_suspended.q";
    public static final String SESSION_COMPLETED_QUEUE = "exchange-service.session_completed.q";

    @Bean
    public TopicExchange educhainEventsExchange() {
        return new TopicExchange(EventTopics.EXCHANGE_EVENTS, true, false);
    }

    @Bean
    public Queue availabilityUpdatedQueue() {
        return QueueBuilder.durable(AVAILABILITY_UPDATED_QUEUE)
                .withArgument("x-dead-letter-exchange", EventTopics.EXCHANGE_EVENTS + ".dlx")
                .build();
    }

    @Bean
    public Queue officeHourBookedQueue() {
        return QueueBuilder.durable(OFFICE_HOUR_BOOKED_QUEUE)
                .withArgument("x-dead-letter-exchange", EventTopics.EXCHANGE_EVENTS + ".dlx")
                .build();
    }

    @Bean
    public Queue exchangeUserSuspendedQueue() {
        return QueueBuilder.durable(USER_SUSPENDED_QUEUE)
                .withArgument("x-dead-letter-exchange", EventTopics.EXCHANGE_EVENTS + ".dlx")
                .build();
    }

    @Bean
    public Queue exchangeSessionCompletedQueue() {
        return QueueBuilder.durable(SESSION_COMPLETED_QUEUE)
                .withArgument("x-dead-letter-exchange", EventTopics.EXCHANGE_EVENTS + ".dlx")
                .build();
    }

    @Bean
    public Binding bindAvailabilityUpdated(Queue availabilityUpdatedQueue, TopicExchange educhainEventsExchange) {
        return BindingBuilder.bind(availabilityUpdatedQueue)
                .to(educhainEventsExchange)
                .with(EventTopics.AVAILABILITY_UPDATED);
    }

    @Bean
    public Binding bindOfficeHourBooked(Queue officeHourBookedQueue, TopicExchange educhainEventsExchange) {
        return BindingBuilder.bind(officeHourBookedQueue)
                .to(educhainEventsExchange)
                .with(EventTopics.MENTORSHIP_OFFICE_HOUR_BOOKED);
    }

    @Bean
    public Binding bindExchangeUserSuspended(Queue exchangeUserSuspendedQueue, TopicExchange educhainEventsExchange) {
        return BindingBuilder.bind(exchangeUserSuspendedQueue)
                .to(educhainEventsExchange)
                .with(EventTopics.USER_SUSPENDED);
    }

    @Bean
    public Binding bindExchangeSessionCompleted(
            Queue exchangeSessionCompletedQueue,
            TopicExchange educhainEventsExchange
    ) {
        return BindingBuilder.bind(exchangeSessionCompletedQueue)
                .to(educhainEventsExchange)
                .with(EventTopics.SESSION_COMPLETED);
    }
}
