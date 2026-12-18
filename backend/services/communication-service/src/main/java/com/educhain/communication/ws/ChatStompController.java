package com.educhain.communication.ws;

import com.educhain.common.core.dto.ApiError;
import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.communication.dto.ChatMessageDto;
import com.educhain.communication.dto.ReadReceiptEvent;
import com.educhain.communication.dto.SendMessageRequest;
import com.educhain.communication.dto.TypingIndicatorEvent;
import com.educhain.communication.service.ChatService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.time.Instant;

/**
 * STOMP message handlers for real-time peer chat messages, typing indicators, and read receipts.
 */
@Controller
@RequiredArgsConstructor
public class ChatStompController {

    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;

    public record TypingCommand(@NotBlank String conversationId, boolean typing) {
    }

    public record ReadCommand(@NotBlank String conversationId) {
    }

    @MessageMapping("/chat.send")
    public void sendMessage(@Valid @Payload SendMessageRequest payload, Principal principal) {
        Long userId = extractUserId(principal);
        ChatMessageDto saved = chatService.sendMessage(userId, payload);
        messagingTemplate.convertAndSend("/topic/conversation." + saved.conversationId(), saved);
    }

    @MessageMapping("/chat.typing")
    public void typing(@Valid @Payload TypingCommand command, Principal principal) {
        Long userId = extractUserId(principal);
        chatService.assertParticipant(userId, command.conversationId());
        TypingIndicatorEvent event = new TypingIndicatorEvent(
                command.conversationId(),
                userId,
                command.typing(),
                Instant.now()
        );
        messagingTemplate.convertAndSend("/topic/conversation." + command.conversationId() + ".typing", event);
    }

    @MessageMapping("/chat.read")
    public void markRead(@Valid @Payload ReadCommand command, Principal principal) {
        Long userId = extractUserId(principal);
        ReadReceiptEvent receipt = chatService.markRead(userId, command.conversationId());
        messagingTemplate.convertAndSend("/topic/conversation." + command.conversationId() + ".read", receipt);
    }

    @MessageExceptionHandler(BusinessException.class)
    @SendToUser("/queue/errors")
    public ApiError handleBusinessException(BusinessException ex) {
        return ApiError.of(ex.getErrorCode(), ex.getMessage());
    }

    @MessageExceptionHandler(Exception.class)
    @SendToUser("/queue/errors")
    public ApiError handleUnexpectedException(Exception ex) {
        return ApiError.of(ErrorCode.VALIDATION_ERROR, ex.getMessage());
    }

    private Long extractUserId(Principal principal) {
        if (principal instanceof StompPrincipal stompPrincipal) {
            return stompPrincipal.user().userId();
        }
        throw BusinessException.unauthorized("Unauthenticated STOMP user");
    }
}
