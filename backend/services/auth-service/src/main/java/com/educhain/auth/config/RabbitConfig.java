package com.educhain.auth.config;

import com.educhain.common.events.model.EventTopics;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ topic exchange and durable queues for {@code auth-service}.
 */
@Configuration
public class RabbitConfig {

    public static final String USER_SUSPENDED_QUEUE = "auth-service.admin.user_suspended.q";
    public static final String MENTOR_APPROVED_QUEUE = "auth-service.mentor.application_approved.q";

    @Bean
    public TopicExchange educhainEventsExchange() {
        return new TopicExchange(EventTopics.EXCHANGE_EVENTS, true, false);
    }

    @Bean
    public Queue authUserSuspendedQueue() {
        return QueueBuilder.durable(USER_SUSPENDED_QUEUE)
                .withArgument("x-dead-letter-exchange", EventTopics.EXCHANGE_EVENTS + ".dlx")
                .build();
    }

    @Bean
    public Queue authMentorApprovedQueue() {
        return QueueBuilder.durable(MENTOR_APPROVED_QUEUE)
                .withArgument("x-dead-letter-exchange", EventTopics.EXCHANGE_EVENTS + ".dlx")
                .build();
    }

    @Bean
    public Binding bindUserSuspended(Queue authUserSuspendedQueue, TopicExchange educhainEventsExchange) {
        return BindingBuilder.bind(authUserSuspendedQueue)
                .to(educhainEventsExchange)
                .with(EventTopics.ADMIN_USER_SUSPENDED);
    }

    @Bean
    public Binding bindMentorApproved(Queue authMentorApprovedQueue, TopicExchange educhainEventsExchange) {
        return BindingBuilder.bind(authMentorApprovedQueue)
                .to(educhainEventsExchange)
                .with(EventTopics.MENTOR_APPLICATION_APPROVED);
    }
}
