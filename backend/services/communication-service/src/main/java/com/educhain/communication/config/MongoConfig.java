package com.educhain.communication.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;

/**
 * Enables Spring Data MongoDB repositories when running with a live MongoDB instance.
 */
@Configuration
@ConditionalOnProperty(name = "educhain.communication.mongo-enabled", havingValue = "true", matchIfMissing = true)
@EnableMongoRepositories(basePackages = "com.educhain.communication.mongo")
public class MongoConfig {
}
