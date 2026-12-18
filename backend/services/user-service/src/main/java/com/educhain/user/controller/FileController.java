package com.educhain.user.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.user.dto.FileUploadResponse;
import com.educhain.user.dto.PresignedUrlResponse;
import com.educhain.user.service.FileStorageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * MinIO file upload and pre-signed URL download endpoints.
 */
@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
@Tag(name = "Files", description = "MinIO object uploads and pre-signed download URLs")
public class FileController {

    private final FileStorageService fileStorageService;

    @Operation(summary = "Upload a file to MinIO (buckets: avatars, skill-media, attachments, mentor-docs)")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<FileUploadResponse>> upload(
            CurrentUser currentUser,
            @RequestParam(value = "bucket", defaultValue = "attachments") String bucket,
            @RequestParam("file") MultipartFile file
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(fileStorageService.upload(currentUser.userId(), bucket, file)));
    }

    @Operation(summary = "Generate a 5-minute pre-signed download URL for a file")
    @GetMapping("/{id}/url")
    public ResponseEntity<ApiResponse<PresignedUrlResponse>> getPresignedUrl(@PathVariable String id) {
        return ResponseEntity.ok(ApiResponse.ok(fileStorageService.getPresignedUrl(id)));
    }
}
