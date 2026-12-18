package com.educhain.user.config;

import com.educhain.common.events.model.EventTopics;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ topology for {@code user-service} event consumers.
 */
@Configuration
public class RabbitConfig {

    public static final String USER_VERIFIED_QUEUE = "user-service.auth.user_verified.q";
    public static final String USER_SUSPENDED_QUEUE = "user-service.auth.user_suspended.q";

    @Bean
    public TopicExchange educhainEventsExchange() {
        return new TopicExchange(EventTopics.EXCHANGE_EVENTS, true, false);
    }

    @Bean
    public Queue userVerifiedQueue() {
        return QueueBuilder.durable(USER_VERIFIED_QUEUE)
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
    public Binding bindUserVerified(Queue userVerifiedQueue, TopicExchange educhainEventsExchange) {
        return BindingBuilder.bind(userVerifiedQueue)
                .to(educhainEventsExchange)
                .with(EventTopics.USER_VERIFIED);
    }

    @Bean
    public Binding bindUserSuspended(Queue userSuspendedQueue, TopicExchange educhainEventsExchange) {
        return BindingBuilder.bind(userSuspendedQueue)
                .to(educhainEventsExchange)
                .with(EventTopics.USER_SUSPENDED);
    }
}
