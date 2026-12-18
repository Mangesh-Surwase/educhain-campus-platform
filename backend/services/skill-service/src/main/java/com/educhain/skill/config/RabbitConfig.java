package com.educhain.skill.config;

import com.educhain.common.events.model.EventTopics;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ topology for {@code skill-service} event consumers.
 */
@Configuration
public class RabbitConfig {

    public static final String REPUTATION_UPDATED_QUEUE = "skill-service.reputation_updated.q";
    public static final String SESSION_COMPLETED_QUEUE = "skill-service.session_completed.q";
    public static final String USER_SUSPENDED_QUEUE = "skill-service.user_suspended.q";

    @Bean
    public TopicExchange educhainEventsExchange() {
        return new TopicExchange(EventTopics.EXCHANGE_EVENTS, true, false);
    }

    @Bean
    public Queue reputationUpdatedQueue() {
        return QueueBuilder.durable(REPUTATION_UPDATED_QUEUE)
                .withArgument("x-dead-letter-exchange", EventTopics.EXCHANGE_EVENTS + ".dlx")
                .build();
    }

    @Bean
    public Queue sessionCompletedQueue() {
        return QueueBuilder.durable(SESSION_COMPLETED_QUEUE)
                .withArgument("x-dead-letter-exchange", EventTopics.EXCHANGE_EVENTS + ".dlx")
                .build();
    }

    @Bean
    public Queue userSuspendedQueue() {
        return QueueBuilder.durable(USER_SUSPENDED_QUEUE)
                .withArgument("x-dead-letter-exchange", EventTopics.EXCHANGE_EVENTS + ".dlx")
                .build();
    }

    @Bean
    public Binding bindReputationUpdated(Queue reputationUpdatedQueue, TopicExchange educhainEventsExchange) {
        return BindingBuilder.bind(reputationUpdatedQueue)
                .to(educhainEventsExchange)
                .with(EventTopics.REPUTATION_UPDATED);
    }

    @Bean
    public Binding bindSessionCompleted(Queue sessionCompletedQueue, TopicExchange educhainEventsExchange) {
        return BindingBuilder.bind(sessionCompletedQueue)
                .to(educhainEventsExchange)
                .with(EventTopics.SESSION_COMPLETED);
    }

    @Bean
    public Binding bindUserSuspended(Queue userSuspendedQueue, TopicExchange educhainEventsExchange) {
        return BindingBuilder.bind(userSuspendedQueue)
                .to(educhainEventsExchange)
                .with(EventTopics.USER_SUSPENDED);
    }
}
