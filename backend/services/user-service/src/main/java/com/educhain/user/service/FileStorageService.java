package com.educhain.user.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.user.config.MinioProperties;
import com.educhain.user.dto.FileUploadResponse;
import com.educhain.user.dto.PresignedUrlResponse;
import com.educhain.user.entity.FileObject;
import com.educhain.user.repository.FileObjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.YearMonth;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Validates file uploads by bucket size limit and MIME whitelist, stores objects in MinIO, and issues pre-signed URLs.
 */
@Service
@RequiredArgsConstructor
public class FileStorageService {

    private record BucketPolicy(long maxBytes, Set<String> allowedMimes) {
    }

    private static final Map<String, BucketPolicy> BUCKET_POLICIES = Map.of(
            "avatars", new BucketPolicy(2L * 1024 * 1024, Set.of("image/jpeg", "image/png", "image/webp")),
            "skill-media", new BucketPolicy(5L * 1024 * 1024, Set.of("image/jpeg", "image/png", "image/webp", "application/pdf")),
            "attachments", new BucketPolicy(5L * 1024 * 1024, Set.of("image/jpeg", "image/png", "image/webp", "application/pdf", "text/plain")),
            "mentor-docs", new BucketPolicy(10L * 1024 * 1024, Set.of("image/jpeg", "image/png", "image/webp", "application/pdf"))
    );

    private final FileObjectRepository fileObjectRepository;
    private final ObjectStoragePort objectStoragePort;
    private final MinioProperties minioProperties;

    /**
     * Uploads a multipart file into the target bucket after enforcing MIME and size constraints.
     */
    @Transactional
    public FileUploadResponse upload(Long ownerId, String bucket, MultipartFile file) {
        String normalizedBucket = bucket == null ? "" : bucket.trim().toLowerCase();
        BucketPolicy policy = BUCKET_POLICIES.get(normalizedBucket);
        if (policy == null) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "Unsupported bucket '" + bucket + "'. Allowed: avatars, skill-media, attachments, mentor-docs");
        }
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Uploaded file must not be empty");
        }
        if (file.getSize() > policy.maxBytes()) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "File exceeds maximum size for " + normalizedBucket + " (" + (policy.maxBytes() / (1024 * 1024)) + " MB)");
        }
        String mime = file.getContentType() != null ? file.getContentType().toLowerCase() : "";
        if (!policy.allowedMimes().contains(mime)) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "MIME type '" + mime + "' is not allowed for bucket " + normalizedBucket);
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to read uploaded file bytes", ex);
        }

        String fileId = UUID.randomUUID().toString();
        String checksum = sha256Hex(bytes);
        String ext = extensionForMime(mime);
        YearMonth ym = YearMonth.now();
        String objectKey = ym.getYear() + "/" + String.format("%02d", ym.getMonthValue()) + "/" + fileId + ext;

        objectStoragePort.putObject(
                normalizedBucket,
                objectKey,
                new ByteArrayInputStream(bytes),
                bytes.length,
                mime
        );

        FileObject entity = new FileObject();
        entity.setId(fileId);
        entity.setOwnerId(ownerId);
        entity.setBucket(normalizedBucket);
        entity.setObjectKey(objectKey);
        entity.setOriginalFilename(sanitizeFilename(file.getOriginalFilename()));
        entity.setMimeType(mime);
        entity.setSizeBytes(bytes.length);
        entity.setChecksumSha256(checksum);
        entity.setStatus("ACTIVE");
        fileObjectRepository.save(entity);

        return new FileUploadResponse(
                fileId,
                normalizedBucket,
                entity.getOriginalFilename(),
                mime,
                bytes.length,
                checksum
        );
    }

    /**
     * Generates a 5-minute pre-signed download URL for an active file object.
     */
    @Transactional(readOnly = true)
    public PresignedUrlResponse getPresignedUrl(String fileId) {
        FileObject file = fileObjectRepository.findById(fileId)
                .filter(f -> "ACTIVE".equals(f.getStatus()))
                .orElseThrow(() -> BusinessException.notFound("File not found"));

        int expiryMin = minioProperties.getPresignedExpiryMinutes();
        String url = objectStoragePort.createPresignedGetUrl(file.getBucket(), file.getObjectKey(), expiryMin);
        return new PresignedUrlResponse(fileId, url, Instant.now().plusSeconds(expiryMin * 60L));
    }

    @Transactional(readOnly = true)
    public String resolvePresignedUrlOrNull(String fileId) {
        if (fileId == null || fileId.isBlank()) {
            return null;
        }
        return fileObjectRepository.findById(fileId)
                .filter(f -> "ACTIVE".equals(f.getStatus()))
                .map(f -> objectStoragePort.createPresignedGetUrl(
                        f.getBucket(), f.getObjectKey(), minioProperties.getPresignedExpiryMinutes()))
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public void assertOwnedActiveFile(String fileId, Long ownerId) {
        FileObject file = fileObjectRepository.findById(fileId)
                .filter(f -> "ACTIVE".equals(f.getStatus()))
                .orElseThrow(() -> BusinessException.notFound("Proof file not found"));
        if (!file.getOwnerId().equals(ownerId)) {
            throw BusinessException.forbidden("You do not own this uploaded file");
        }
    }

    private String sha256Hex(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private String extensionForMime(String mime) {
        return switch (mime) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            case "application/pdf" -> ".pdf";
            case "text/plain" -> ".txt";
            default -> "";
        };
    }

    private String sanitizeFilename(String name) {
        if (name == null || name.isBlank()) {
            return "file";
        }
        String clean = name.replaceAll("[^A-Za-z0-9._-]", "_");
        return clean.length() > 255 ? clean.substring(0, 255) : clean;
    }
}
