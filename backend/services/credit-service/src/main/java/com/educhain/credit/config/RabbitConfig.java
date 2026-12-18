package com.educhain.credit.config;

import com.educhain.common.events.model.EventTopics;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ topic exchange and durable DLQ-backed queues for {@code credit-service}.
 */
@Configuration
public class RabbitConfig {

    public static final String USER_VERIFIED_QUEUE = "credit-service.user_verified.q";
    public static final String EXCHANGE_ACCEPTED_QUEUE = "credit-service.exchange_accepted.q";
    public static final String EXCHANGE_CANCELLED_QUEUE = "credit-service.exchange_cancelled.q";
    public static final String SCHEDULE_CANCELLED_QUEUE = "credit-service.schedule_cancelled.q";
    public static final String SESSION_COMPLETED_QUEUE = "credit-service.session_completed.q";
    public static final String SESSION_NO_SHOW_QUEUE = "credit-service.session_no_show.q";
    public static final String REVIEW_SUBMITTED_QUEUE = "credit-service.review_submitted.q";

    @Bean
    public TopicExchange educhainEventsExchange() {
        return new TopicExchange(EventTopics.EXCHANGE_EVENTS, true, false);
    }

    private Queue dlqQueue(String name) {
        return QueueBuilder.durable(name)
                .withArgument("x-dead-letter-exchange", EventTopics.EXCHANGE_EVENTS + ".dlx")
                .build();
    }

    @Bean
    public Queue creditUserVerifiedQueue() {
        return dlqQueue(USER_VERIFIED_QUEUE);
    }

    @Bean
    public Queue creditExchangeAcceptedQueue() {
        return dlqQueue(EXCHANGE_ACCEPTED_QUEUE);
    }

    @Bean
    public Queue creditExchangeCancelledQueue() {
        return dlqQueue(EXCHANGE_CANCELLED_QUEUE);
    }

    @Bean
    public Queue creditScheduleCancelledQueue() {
        return dlqQueue(SCHEDULE_CANCELLED_QUEUE);
    }

    @Bean
    public Queue creditSessionCompletedQueue() {
        return dlqQueue(SESSION_COMPLETED_QUEUE);
    }

    @Bean
    public Queue creditSessionNoShowQueue() {
        return dlqQueue(SESSION_NO_SHOW_QUEUE);
    }

    @Bean
    public Queue creditReviewSubmittedQueue() {
        return dlqQueue(REVIEW_SUBMITTED_QUEUE);
    }

    @Bean
    public Binding bindCreditUserVerified(Queue creditUserVerifiedQueue, TopicExchange educhainEventsExchange) {
        return BindingBuilder.bind(creditUserVerifiedQueue).to(educhainEventsExchange).with(EventTopics.USER_VERIFIED);
    }

    @Bean
    public Binding bindCreditExchangeAccepted(Queue creditExchangeAcceptedQueue, TopicExchange educhainEventsExchange) {
        return BindingBuilder.bind(creditExchangeAcceptedQueue).to(educhainEventsExchange).with(EventTopics.EXCHANGE_ACCEPTED);
    }

    @Bean
    public Binding bindCreditExchangeCancelled(Queue creditExchangeCancelledQueue, TopicExchange educhainEventsExchange) {
        return BindingBuilder.bind(creditExchangeCancelledQueue).to(educhainEventsExchange).with(EventTopics.EXCHANGE_CANCELLED);
    }

    @Bean
    public Binding bindCreditScheduleCancelled(Queue creditScheduleCancelledQueue, TopicExchange educhainEventsExchange) {
        return BindingBuilder.bind(creditScheduleCancelledQueue).to(educhainEventsExchange).with(EventTopics.SCHEDULE_CANCELLED);
    }

    @Bean
    public Binding bindCreditSessionCompleted(Queue creditSessionCompletedQueue, TopicExchange educhainEventsExchange) {
        return BindingBuilder.bind(creditSessionCompletedQueue).to(educhainEventsExchange).with(EventTopics.SESSION_COMPLETED);
    }

    @Bean
    public Binding bindCreditSessionNoShow(Queue creditSessionNoShowQueue, TopicExchange educhainEventsExchange) {
        return BindingBuilder.bind(creditSessionNoShowQueue).to(educhainEventsExchange).with(EventTopics.SESSION_NO_SHOW);
    }

    @Bean
    public Binding bindCreditReviewSubmitted(Queue creditReviewSubmittedQueue, TopicExchange educhainEventsExchange) {
        return BindingBuilder.bind(creditReviewSubmittedQueue).to(educhainEventsExchange).with(EventTopics.REVIEW_SUBMITTED);
    }
}
