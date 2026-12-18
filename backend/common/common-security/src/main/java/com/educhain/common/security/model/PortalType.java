package com.educhain.common.security.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;

/**
 * Portal audience claims enforced across the 3 EduChain portals and internal service traffic.
 */
@Getter
@RequiredArgsConstructor
public enum PortalType {
    STUDENT("student"),
    MENTOR("mentor"),
    ADMIN("admin"),
    INTERNAL("internal");

    private final String audience;

    public static PortalType fromAudience(String aud) {
        return Arrays.stream(values())
                .filter(p -> p.audience.equalsIgnoreCase(aud))
                .findFirst()
                .orElse(null);
    }
}
