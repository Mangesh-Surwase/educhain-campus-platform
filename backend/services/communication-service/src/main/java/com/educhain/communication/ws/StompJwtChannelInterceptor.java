package com.educhain.communication.ws;

import com.educhain.common.security.jwt.JwksTokenVerifier;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.communication.service.ChatService;
import com.educhain.communication.service.PresenceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import java.security.Principal;
import java.util.List;

/**
 * Authenticates STOMP {@code CONNECT} frames via Bearer JWT and enforces conversation subscription ownership.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StompJwtChannelInterceptor implements ChannelInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String TOPIC_CONV_PREFIX = "/topic/conversation.";

    private final JwksTokenVerifier tokenVerifier;
    private final PresenceService presenceService;
    @Lazy
    private final ChatService chatService;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }

        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            String token = extractBearerToken(accessor);
            if (token == null || token.isBlank()) {
                throw new MessagingException("Missing Bearer access token in STOMP CONNECT headers");
            }
            CurrentUser user = tokenVerifier.verify(token);
            if (!isAllowedPortal(user.portal())) {
                throw new MessagingException("Unsupported portal for real-time messaging");
            }
            accessor.setUser(new StompPrincipal(user));
            presenceService.markOnline(user.userId(), accessor.getSessionId());
        } else if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            StompPrincipal principal = requirePrincipal(accessor.getUser());
            String destination = accessor.getDestination();
            if (destination != null && destination.startsWith(TOPIC_CONV_PREFIX)) {
                String conversationId = extractConversationId(destination);
                if (!chatService.isParticipant(conversationId, principal.user().userId())) {
                    throw new MessagingException("Forbidden: not a participant in conversation " + conversationId);
                }
            }
        } else if (StompCommand.SEND.equals(accessor.getCommand())) {
            StompPrincipal principal = requirePrincipal(accessor.getUser());
            presenceService.refresh(principal.user().userId());
        }

        return message;
    }

    private String extractBearerToken(StompHeaderAccessor accessor) {
        String header = firstNativeHeader(accessor, "Authorization");
        if (header == null) {
            header = firstNativeHeader(accessor, "authorization");
        }
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            return header.substring(BEARER_PREFIX.length()).trim();
        }
        return null;
    }

    private String firstNativeHeader(StompHeaderAccessor accessor, String name) {
        List<String> values = accessor.getNativeHeader(name);
        return (values != null && !values.isEmpty()) ? values.get(0) : null;
    }

    private StompPrincipal requirePrincipal(Principal principal) {
        if (principal instanceof StompPrincipal stompPrincipal) {
            return stompPrincipal;
        }
        throw new MessagingException("Unauthenticated STOMP session");
    }

    private boolean isAllowedPortal(String portal) {
        return "student".equalsIgnoreCase(portal)
                || "mentor".equalsIgnoreCase(portal)
                || "admin".equalsIgnoreCase(portal);
    }

    private String extractConversationId(String destination) {
        String remainder = destination.substring(TOPIC_CONV_PREFIX.length());
        if (remainder.endsWith(".typing")) {
            return remainder.substring(0, remainder.length() - ".typing".length());
        }
        if (remainder.endsWith(".read")) {
            return remainder.substring(0, remainder.length() - ".read".length());
        }
        return remainder;
    }
}
