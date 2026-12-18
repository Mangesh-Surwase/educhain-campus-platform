package com.educhain.communication.ws;

import com.educhain.common.security.model.CurrentUser;

import java.security.Principal;

/**
 * STOMP {@link Principal} carrying the authenticated {@link CurrentUser} across WebSocket frames.
 */
public record StompPrincipal(CurrentUser user) implements Principal {

    @Override
    public String getName() {
        return String.valueOf(user.userId());
    }
}
