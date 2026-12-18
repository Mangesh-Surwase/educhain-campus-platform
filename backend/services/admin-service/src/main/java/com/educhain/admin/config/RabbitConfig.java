package com.educhain.admin.config;

import com.educhain.common.events.model.EventTopics;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String ADMIN_SAFETY_REPORTED_QUEUE = "admin.session.safety_reported";

    @Bean
    public TopicExchange educhainEventsExchange() {
        return new TopicExchange(EventTopics.EXCHANGE_EVENTS, true, false);
    }

    @Bean
    public Queue adminSafetyReportedQueue() {
        return QueueBuilder.durable(ADMIN_SAFETY_REPORTED_QUEUE).build();
    }

    @Bean
    public Binding bindSessionSafetyReported(Queue adminSafetyReportedQueue, TopicExchange educhainEventsExchange) {
        return BindingBuilder.bind(adminSafetyReportedQueue)
                .to(educhainEventsExchange)
                .with(EventTopics.SESSION_SAFETY_REPORTED);
    }
}
