package com.educhain.communication.ws;

import com.educhain.communication.service.PresenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/**
 * Clears WebSocket session presence when a client disconnects cleanly or times out.
 */
@Component
@RequiredArgsConstructor
public class WebSocketPresenceListener {

    private final PresenceService presenceService;

    @EventListener
    public void handleDisconnect(SessionDisconnectEvent event) {
        if (event.getUser() instanceof StompPrincipal principal) {
            presenceService.markOffline(principal.user().userId(), event.getSessionId());
        }
    }
}
