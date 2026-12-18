package com.educhain.auth.dto;

import java.util.List;

public record TotpConfirmResponse(
        boolean enabled,
        List<String> recoveryCodes
) {
}
