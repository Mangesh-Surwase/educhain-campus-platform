package com.educhain.common.security.aspect;

import com.educhain.common.security.model.CurrentUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * SpEL helper bean exposed as {@code @portal} for {@code @PreAuthorize} expressions (Section 13.2).
 */
public class PortalGuard {

    public boolean is(String expectedPortal) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof CurrentUser user)) {
            return false;
        }
        return expectedPortal != null && expectedPortal.equalsIgnoreCase(user.portal());
    }
}
