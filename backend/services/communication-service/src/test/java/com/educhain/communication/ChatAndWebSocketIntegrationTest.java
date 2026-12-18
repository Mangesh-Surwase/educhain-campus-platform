package com.educhain.communication;

import com.educhain.common.core.dto.ApiError;
import com.educhain.common.events.model.EventEnvelope;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEvent;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.common.security.jwt.JwksTokenVerifier;
import com.educhain.common.security.model.PortalType;
import com.educhain.common.test.TestJwtFactory;
import com.educhain.communication.client.UserDirectoryPort;
import com.educhain.communication.dto.ChatAttachmentDto;
import com.educhain.communication.dto.ChatMessageDto;
import com.educhain.communication.dto.NotificationDto;
import com.educhain.communication.dto.ReadReceiptEvent;
import com.educhain.communication.dto.SendMessageRequest;
import com.educhain.communication.dto.TypingIndicatorEvent;
import com.educhain.communication.event.CommunicationEventListener;
import com.educhain.communication.repository.OutboxEventRepository;
import com.educhain.communication.service.InMemoryChatRateLimiter;
import com.educhain.communication.service.InMemoryPresenceService;
import com.educhain.communication.ws.ChatStompController;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ChatAndWebSocketIntegrationTest {

    @TestConfiguration
    static class TestConfig {
        @Bean
        @Primary
        JwksTokenVerifier testJwksTokenVerifier() {
            return new JwksTokenVerifier(TestJwtFactory.publicKey());
        }
    }

    @LocalServerPort
    private int port;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InMemoryPresenceService presenceService;

    @Autowired
    private InMemoryChatRateLimiter rateLimiter;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private CommunicationEventListener eventListener;

    @MockitoBean
    private UserDirectoryPort userDirectoryPort;

    @MockitoBean
    private JavaMailSender mailSender;

    @BeforeEach
    void resetState() {
        presenceService.clear();
        rateLimiter.reset();
        outboxEventRepository.deleteAll();
    }

    private String jwt(long userId, PortalType portal, List<String> roles) {
        return TestJwtFactory.createToken(userId, "u" + userId + "@college.edu.in", portal, roles);
    }

    private WebSocketStompClient stompClient() {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        MappingJackson2MessageConverter converter = new MappingJackson2MessageConverter();
        converter.setObjectMapper(objectMapper);
        client.setMessageConverter(converter);
        return client;
    }

    private StompSession connectStomp(WebSocketStompClient client, String token) throws Exception {
        StompHeaders connectHeaders = new StompHeaders();
        if (token != null) {
            connectHeaders.add("Authorization", "Bearer " + token);
        }
        return client.connectAsync(
                "ws://localhost:" + port + "/ws",
                new WebSocketHttpHeaders(),
                connectHeaders,
                new StompSessionHandlerAdapter() {}
        ).get(5, TimeUnit.SECONDS);
    }

    @Test
    void enforcesBlockChecksRestDeduplicationStompJwtRateLimitAndOfflineOutboxNotifications() throws Exception {
        long aliceId = 8201L;
        long bobId = 8202L;
        long blockedId = 8203L;
        long offlineUserId = 8204L;

        when(userDirectoryPort.getUserSummary(aliceId)).thenReturn(Optional.of(
                new UserDirectoryPort.UserSummary(aliceId, "Alice Sharma", 1L, "COMP", 3, null, true, new BigDecimal("96.0"))));
        when(userDirectoryPort.getUserSummary(bobId)).thenReturn(Optional.of(
                new UserDirectoryPort.UserSummary(bobId, "Bob Kulkarni", 1L, "IT", 4, null, true, new BigDecimal("99.0"))));
        when(userDirectoryPort.getUserSummary(offlineUserId)).thenReturn(Optional.of(
                new UserDirectoryPort.UserSummary(offlineUserId, "Charu Rao", 1L, "ENTC", 2, null, true, new BigDecimal("95.0"))));
        when(userDirectoryPort.isBlocked(aliceId, blockedId)).thenReturn(true);
        when(userDirectoryPort.isBlocked(blockedId, aliceId)).thenReturn(true);

        String aliceToken = jwt(aliceId, PortalType.STUDENT, List.of("STUDENT"));
        String bobToken = jwt(bobId, PortalType.MENTOR, List.of("MENTOR"));
        String outsiderToken = jwt(offlineUserId, PortalType.STUDENT, List.of("STUDENT"));

        // 1. Blocked peer cannot start a conversation
        mockMvc.perform(post("/api/chat/conversations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "participantId", blockedId,
                                "contextType", "REQUEST",
                                "contextId", 10L
                        ))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("USER_BLOCKED"));

        // 2. Start & deduplicate contextual conversation between Alice and Bob
        String startPayload = objectMapper.writeValueAsString(Map.of(
                "participantId", bobId,
                "contextType", "REQUEST",
                "contextId", 55L
        ));
        String convResp1 = mockMvc.perform(post("/api/chat/conversations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(startPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.peerId").value(bobId))
                .andExpect(jsonPath("$.data.contextType").value("REQUEST"))
                .andReturn().getResponse().getContentAsString();
        String convId = objectMapper.readTree(convResp1).path("data").path("id").asText();

        String bobSameConv = mockMvc.perform(post("/api/chat/conversations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "participantId", aliceId,
                                "contextType", "REQUEST",
                                "contextId", 55L
                        ))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(objectMapper.readTree(bobSameConv).path("data").path("id").asText()).isEqualTo(convId);

        // Non-participant is denied history access
        mockMvc.perform(get("/api/chat/conversations/" + convId + "/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken))
                .andExpect(status().isForbidden());

        // 3. STOMP rejects unauthenticated connection without Bearer JWT
        WebSocketStompClient wsClient = stompClient();
        assertThatThrownBy(() -> connectStomp(wsClient, null))
                .isInstanceOf(Exception.class);

        // 4. Alice & Bob connect cleanly over STOMP /ws with Bearer JWT
        StompSession aliceSession = connectStomp(wsClient, aliceToken);
        StompSession bobSession = connectStomp(wsClient, bobToken);
        assertThat(presenceService.isOnline(aliceId)).isTrue();
        assertThat(presenceService.isOnline(bobId)).isTrue();

        BlockingQueue<ChatMessageDto> bobMessages = new LinkedBlockingQueue<>();
        BlockingQueue<TypingIndicatorEvent> bobTyping = new LinkedBlockingQueue<>();
        BlockingQueue<ReadReceiptEvent> aliceReceipts = new LinkedBlockingQueue<>();
        BlockingQueue<NotificationDto> bobNotifications = new LinkedBlockingQueue<>();
        BlockingQueue<ApiError> aliceErrors = new LinkedBlockingQueue<>();

        bobSession.subscribe("/topic/conversation." + convId, new JsonFrameHandler<>(ChatMessageDto.class, bobMessages));
        bobSession.subscribe("/topic/conversation." + convId + ".typing", new JsonFrameHandler<>(TypingIndicatorEvent.class, bobTyping));
        bobSession.subscribe("/user/queue/notifications", new JsonFrameHandler<>(NotificationDto.class, bobNotifications));
        aliceSession.subscribe("/topic/conversation." + convId + ".read", new JsonFrameHandler<>(ReadReceiptEvent.class, aliceReceipts));
        aliceSession.subscribe("/user/queue/errors", new JsonFrameHandler<>(ApiError.class, aliceErrors));
        Thread.sleep(150);

        // 5. Alice sends message with profanity + attachment via STOMP /app/chat.send
        aliceSession.send("/app/chat.send", new SendMessageRequest(
                convId,
                "Hi Bob, ignoring badword here are my notes",
                List.of(new ChatAttachmentDto("file-uuid-1", "dsa-sheet.pdf", 12000L, "application/pdf"))
        ));

        ChatMessageDto received = bobMessages.poll(5, TimeUnit.SECONDS);
        assertThat(received).isNotNull();
        assertThat(received.text()).isEqualTo("Hi Bob, ignoring ******* here are my notes");
        assertThat(received.attachments()).hasSize(1);
        assertThat(received.deliveryState()).isEqualTo("DELIVERED");

        // Typing indicator broadcast
        aliceSession.send("/app/chat.typing", new ChatStompController.TypingCommand(convId, true));
        TypingIndicatorEvent typing = bobTyping.poll(5, TimeUnit.SECONDS);
        assertThat(typing).isNotNull();
        assertThat(typing.userId()).isEqualTo(aliceId);
        assertThat(typing.typing()).isTrue();

        // Bob marks read via STOMP /app/chat.read -> Alice gets read receipt & unread resets to 0
        bobSession.send("/app/chat.read", new ChatStompController.ReadCommand(convId));
        ReadReceiptEvent receipt = aliceReceipts.poll(5, TimeUnit.SECONDS);
        assertThat(receipt).isNotNull();
        assertThat(receipt.readerId()).isEqualTo(bobId);

        mockMvc.perform(get("/api/chat/conversations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].unreadCount").value(0))
                .andExpect(jsonPath("$.data[0].peerOnline").value(true));

        // 6. Rate limiting: 20 messages total allowed in 10s (1 already sent -> 19 more succeed, 21st errors)
        for (int i = 0; i < 19; i++) {
            aliceSession.send("/app/chat.send", new SendMessageRequest(convId, "Burst msg " + i, null));
            assertThat(bobMessages.poll(5, TimeUnit.SECONDS)).isNotNull();
        }
        aliceSession.send("/app/chat.send", new SendMessageRequest(convId, "21st blocked message", null));
        ApiError rateLimitErr = aliceErrors.poll(5, TimeUnit.SECONDS);
        assertThat(rateLimitErr).isNotNull();
        assertThat(rateLimitErr.code()).isEqualTo("RATE_LIMITED");

        // Verify REST history returns bounded ordered messages
        String historyResp = mockMvc.perform(get("/api/chat/conversations/" + convId + "/messages?limit=5")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode historyData = objectMapper.readTree(historyResp).path("data");
        assertThat(historyData).hasSize(5);

        // 7. Offline recipient triggers Outbox chat.message_sent + EventListener pushes live notification
        String offlineConvResp = mockMvc.perform(post("/api/chat/conversations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("participantId", offlineUserId))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String offlineConvId = objectMapper.readTree(offlineConvResp).path("data").path("id").asText();

        rateLimiter.reset();
        aliceSession.send("/app/chat.send", new SendMessageRequest(offlineConvId, "Ping while Charu is offline", null));
        Thread.sleep(200);

        List<OutboxEvent> outboxEvents = outboxEventRepository.findAll();
        assertThat(outboxEvents).anyMatch(e -> EventTopics.CHAT_MESSAGE_SENT.equals(e.getEventType()));

        // Simulate consumer pushing a live IN_APP alert to connected Bob over /user/queue/notifications
        String chatAlertJson = objectMapper.writeValueAsString(EventEnvelope.of(
                EventTopics.CHAT_MESSAGE_SENT,
                "communication-service",
                new DomainPayloads.ChatMessageSentPayload(convId, "msg-1", aliceId, bobId, "Ping!", Instant.now())
        ));
        eventListener.onChatMessageSent(chatAlertJson);
        NotificationDto pushed = bobNotifications.poll(5, TimeUnit.SECONDS);
        assertThat(pushed).isNotNull();
        assertThat(pushed.type()).isEqualTo("CHAT_MESSAGE");
        assertThat(pushed.deepLink()).contains(convId);

        aliceSession.disconnect();
        bobSession.disconnect();
        wsClient.stop();
    }

    private record JsonFrameHandler<T>(Class<T> type, BlockingQueue<T> queue) implements StompFrameHandler {
        @Override
        public Type getPayloadType(StompHeaders headers) {
            return type;
        }

        @Override
        @SuppressWarnings("unchecked")
        public void handleFrame(StompHeaders headers, Object payload) {
            if (payload != null) {
                queue.offer((T) payload);
            }
        }
    }
}
