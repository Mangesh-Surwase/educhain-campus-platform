package com.educhain.mentorship.config;

import com.educhain.common.events.model.EventTopics;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ exchange configuration for {@code mentorship-service}.
 */
@Configuration
public class RabbitConfig {

    @Bean
    public TopicExchange educhainEventsExchange() {
        return new TopicExchange(EventTopics.EXCHANGE_EVENTS, true, false);
    }
}
