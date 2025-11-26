package com.ahmadda.infra.notification.mail.outbox.event;

import com.ahmadda.infra.notification.mail.EmailSender;
import com.ahmadda.infra.notification.mail.outbox.EmailOutboxRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.stream.ObjectRecord;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.stream.StreamListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class EmailStreamConsumer implements StreamListener<String, ObjectRecord<String, PendingOutboxEventPayload>> {

    private final EmailSender emailSender;
    private final EmailOutboxRepository emailOutboxRepository;
    private final RedisTemplate<String, Object> redisTemplate; // ACK 전송용

    private static final String STREAM_KEY = "email:outbox:stream";
    private static final String CONSUMER_GROUP = "email-group";

    @Override
    @Transactional
    public void onMessage(final ObjectRecord<String, PendingOutboxEventPayload> message) {
        PendingOutboxEventPayload event = message.getValue();
        String msgId = message.getId()
                .getValue();

        log.info("[Consumer] 수신: outboxId={}, subject={}", event.outboxId(), event.subject());

        try {
            emailSender.sendEmails(
                    event.recipientEmails(),
                    event.subject(),
                    event.body()
            );

            emailOutboxRepository.deleteById(event.outboxId());

            redisTemplate.opsForStream()
                    .acknowledge(STREAM_KEY, CONSUMER_GROUP, message.getId());

            log.info("[Consumer] 처리 완료 & ACK 전송: {}", msgId);

        } catch (Exception e) {
            log.error("[Consumer] 처리 실패 msgId={}, outboxId={}", msgId, event.outboxId(), e);
            throw e;
        }
    }
}
