package com.educhain.user.service;

import com.educhain.user.config.MinioProperties;
import io.minio.BucketExistsArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.http.Method;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.concurrent.TimeUnit;

/**
 * MinIO S3 adapter using separate internal upload client and public-host pre-signer (for Docker-to-browser URLs).
 */
@Component
@RequiredArgsConstructor
public class MinioObjectStorageAdapter implements ObjectStoragePort {

    private final MinioProperties properties;
    private MinioClient uploadClient;
    private MinioClient presignClient;

    @PostConstruct
    void init() {
        this.uploadClient = MinioClient.builder()
                .endpoint(properties.getEndpoint())
                .credentials(properties.getAccessKey(), properties.getSecretKey())
                .build();

        String publicEndpoint = (properties.getPublicEndpoint() != null && !properties.getPublicEndpoint().isBlank())
                ? properties.getPublicEndpoint()
                : properties.getEndpoint();
        this.presignClient = MinioClient.builder()
                .endpoint(publicEndpoint)
                .credentials(properties.getAccessKey(), properties.getSecretKey())
                .region("us-east-1")
                .build();
    }

    @Override
    public void putObject(String bucket, String objectKey, InputStream data, long size, String contentType) {
        try {
            boolean exists = uploadClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
            if (!exists) {
                uploadClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
            }
            uploadClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucket)
                            .object(objectKey)
                            .stream(data, size, -1)
                            .contentType(contentType)
                            .build()
            );
        } catch (Exception ex) {
            throw new IllegalStateException("Failed uploading object to MinIO bucket " + bucket, ex);
        }
    }

    @Override
    public String createPresignedGetUrl(String bucket, String objectKey, int expiryMinutes) {
        try {
            return presignClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .method(Method.GET)
                            .bucket(bucket)
                            .object(objectKey)
                            .expiry(expiryMinutes, TimeUnit.MINUTES)
                            .build()
            );
        } catch (Exception ex) {
            throw new IllegalStateException("Failed generating pre-signed URL for " + objectKey, ex);
        }
    }
}
