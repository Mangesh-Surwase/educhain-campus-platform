package com.educhain.user.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * MinIO S3 object storage connection and pre-signed URL expiry configuration.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "educhain.minio")
public class MinioProperties {
    private String endpoint = "http://localhost:9000";
    private String publicEndpoint = "http://localhost:9000";
    private String accessKey = "";
    private String secretKey = "";
    private int presignedExpiryMinutes = 5;
}
