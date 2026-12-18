package com.educhain.common.security.model;

import java.util.Set;

/**
 * Authenticated user principal extracted from the validated RS256 JWT.
 */
public record CurrentUser(
        Long userId,
        Long tenantId,
        String email,
        Set<String> roles,
        String portal
) {
    public boolean hasRole(String role) {
        if (roles == null || role == null) {
            return false;
        }
        String normalized = role.startsWith("ROLE_") ? role.substring(5) : role;
        return roles.contains(normalized) || roles.contains("ROLE_" + normalized);
    }

    public boolean isPortal(PortalType portalType) {
        return portalType != null && portalType.getAudience().equalsIgnoreCase(portal);
    }
}
