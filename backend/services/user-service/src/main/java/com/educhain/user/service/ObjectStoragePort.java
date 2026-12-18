package com.educhain.user.service;

import java.io.InputStream;

/**
 * Abstraction over S3/MinIO object storage so file upload and pre-signing can be swapped or mocked cleanly.
 */
public interface ObjectStoragePort {

    void putObject(String bucket, String objectKey, InputStream data, long size, String contentType);

    String createPresignedGetUrl(String bucket, String objectKey, int expiryMinutes);
}
