package com.educhain.auth.dto;

public record TotpSetupResponse(
        String secret,
        String otpauthUri
) {
}
