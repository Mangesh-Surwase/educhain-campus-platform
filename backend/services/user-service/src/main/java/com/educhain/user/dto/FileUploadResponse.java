package com.educhain.user.dto;

public record FileUploadResponse(
        String fileId,
        String bucket,
        String originalFilename,
        String mimeType,
        long sizeBytes,
        String checksumSha256
) {
}
