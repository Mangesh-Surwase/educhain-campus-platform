package com.educhain.communication.service;

import com.educhain.communication.mongo.ConversationDoc;
import com.educhain.communication.mongo.ConversationMongoRepository;
import com.educhain.communication.mongo.MessageDoc;
import com.educhain.communication.mongo.MessageMongoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MongoChatStoreTest {

    @Mock
    private ConversationMongoRepository conversationRepository;

    @Mock
    private MessageMongoRepository messageRepository;

    @InjectMocks
    private MongoChatStore store;

    @Test
    void findsDirectConversationAndCursorMessagesAndMarksReadCleanly() {
        ConversationDoc conv = new ConversationDoc();
        conv.setId("conv-1");
        conv.setType("DIRECT");
        conv.setParticipantIds(List.of(10L, 20L));
        conv.setContextType("REQUEST");
        conv.setContextId(55L);

        when(conversationRepository.findByParticipantIdsContainingOrderByUpdatedAtDesc(10L))
                .thenReturn(List.of(conv));

        assertThat(store.findDirectConversation(List.of(10L, 20L), "REQUEST", 55L))
                .contains(conv);

        Instant cursor = Instant.now();
        store.findRecentMessages("conv-1", null, 25);
        verify(messageRepository).findByConversationIdAndDeletedFalseOrderByCreatedAtDesc(
                "conv-1", PageRequest.of(0, 25));

        store.findRecentMessages("conv-1", cursor, 15);
        verify(messageRepository).findByConversationIdAndDeletedFalseAndCreatedAtBeforeOrderByCreatedAtDesc(
                "conv-1", cursor, PageRequest.of(0, 15));

        MessageDoc m1 = new MessageDoc();
        m1.setId("m-1");
        m1.setConversationId("conv-1");
        m1.setSenderId(10L);
        m1.setReadBy(new ArrayList<>(List.of(10L)));

        when(messageRepository.findByConversationIdAndDeletedFalse("conv-1")).thenReturn(List.of(m1));
        int updated = store.markMessagesReadByUser("conv-1", 20L);

        assertThat(updated).isEqualTo(1);
        assertThat(m1.getReadBy()).containsExactly(10L, 20L);
        assertThat(m1.getDeliveryState()).isEqualTo("READ");
        verify(messageRepository).save(any(MessageDoc.class));
    }
}
