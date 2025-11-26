package com.ahmadda.infra.notification.mail.outbox.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.stream.ObjectRecord;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.mail.MailSender;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxEventConsumer {

    private final MailSender mailSender;
    private final RedisTemplate<String, String> redisTemplate;

    public OutboxEventConsumer(final RedisTemplate<String, String> redisTemplate, final MailSender mailSender) {
        this.mailSender = mailSender;
        this.redisTemplate = redisTemplate;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleOutboxEvent(final PendingOutboxEventPayload event) {
        ObjectRecord<String, PendingOutboxEventPayload> record = StreamRecords.newRecord()
                .in("email:outbox:stream")
                .ofObject(event);

        redisTemplate.opsForStream()
                .add(record);
    }

    public void consumeOutboxEvent(final PendingOutboxEventPayload event) {
        ObjectRecord<String, PendingOutboxEventPayload> record = StreamRecords.newRecord()
                .in("email:outbox:stream")
                .ofObject(event);

        redisTemplate.opsForStream()
                .add(record);
    }
}
