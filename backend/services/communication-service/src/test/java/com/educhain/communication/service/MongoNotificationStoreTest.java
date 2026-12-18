package com.educhain.communication.service;

import com.educhain.communication.mongo.NotificationDoc;
import com.educhain.communication.mongo.NotificationMongoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MongoNotificationStoreTest {

    @Test
    void delegatesQueriesAndMarkAllReadCleanlyToMongoRepository() {
        NotificationMongoRepository repo = mock(NotificationMongoRepository.class);
        MongoNotificationStore store = new MongoNotificationStore(repo);

        NotificationDoc d1 = new NotificationDoc();
        d1.setId("n1");
        d1.setUserId(42L);
        d1.setCreatedAt(Instant.now());

        PageRequest pageable = PageRequest.of(0, 10);
        when(repo.findByUserIdAndReadAtIsNullOrderByCreatedAtDesc(42L, pageable))
                .thenReturn(new PageImpl<>(List.of(d1), pageable, 1));
        when(repo.findByUserIdAndReadAtIsNull(42L)).thenReturn(List.of(d1));

        Page<NotificationDoc> unreadPage = store.findByUser(42L, true, pageable);
        assertThat(unreadPage.getTotalElements()).isEqualTo(1);

        Instant now = Instant.now();
        int updated = store.markAllRead(42L, now);
        assertThat(updated).isEqualTo(1);
        assertThat(d1.getReadAt()).isEqualTo(now);
        verify(repo).saveAll(any());
    }
}
