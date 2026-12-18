package com.educhain.communication.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import com.educhain.communication.dto.ChatMessageDto;
import com.educhain.communication.dto.ConversationDto;
import com.educhain.communication.dto.ReadReceiptEvent;
import com.educhain.communication.dto.StartConversationRequest;
import com.educhain.communication.service.ChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

/**
 * REST endpoints for conversation discovery, contextual thread creation, history pagination, and read receipts (Section 12.11).
 */
@Validated
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
@RequirePortal({PortalType.STUDENT, PortalType.MENTOR, PortalType.ADMIN})
@Tag(name = "Chat", description = "1:1 peer chat conversations, cursor history, and read status")
public class ChatController {

    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;

    @GetMapping("/conversations")
    @Operation(summary = "List caller conversations ordered by latest activity")
    public ApiResponse<List<ConversationDto>> listConversations(CurrentUser user) {
        return ApiResponse.ok(chatService.listConversations(user.userId()));
    }

    @PostMapping("/conversations")
    @Operation(summary = "Start or reuse a direct conversation by participant and optional context")
    public ApiResponse<ConversationDto> startConversation(
            CurrentUser user,
            @Valid @RequestBody StartConversationRequest body
    ) {
        return ApiResponse.ok(chatService.startOrGetConversation(user.userId(), user.tenantId(), body));
    }

    @GetMapping("/conversations/{id}/messages")
    @Operation(summary = "Fetch messages in a conversation older than optional cursor timestamp, ordered oldest-to-newest")
    public ApiResponse<List<ChatMessageDto>> getMessages(
            CurrentUser user,
            @PathVariable String id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant before,
            @RequestParam(defaultValue = "30") @Min(1) @Max(100) int limit
    ) {
        return ApiResponse.ok(chatService.getMessages(user.userId(), id, before, limit));
    }

    @PostMapping("/conversations/{id}/read")
    @Operation(summary = "Mark conversation messages read for caller and broadcast STOMP read receipt")
    public ApiResponse<ReadReceiptEvent> markRead(CurrentUser user, @PathVariable String id) {
        ReadReceiptEvent receipt = chatService.markRead(user.userId(), id);
        messagingTemplate.convertAndSend("/topic/conversation." + id + ".read", receipt);
        return ApiResponse.ok(receipt);
    }
}
