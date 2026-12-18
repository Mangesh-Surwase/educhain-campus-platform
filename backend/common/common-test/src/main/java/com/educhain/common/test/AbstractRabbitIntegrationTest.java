package com.educhain.common.test;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Shared Testcontainers base class providing a RabbitMQ 3 container for event integration tests.
 */
@Testcontainers
public abstract class AbstractRabbitIntegrationTest {

    @Container
    @ServiceConnection
    protected static final RabbitMQContainer RABBITMQ = new RabbitMQContainer("rabbitmq:3.13-management-alpine");
}
