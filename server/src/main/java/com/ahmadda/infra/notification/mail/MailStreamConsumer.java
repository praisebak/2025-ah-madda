package com.ahmadda.infra.notification.mail;

import com.ahmadda.infra.notification.mail.dto.EmailStreamMessage;
import com.ahmadda.infra.notification.mail.mq.RedisStreamKey;
import com.ahmadda.infra.notification.mail.outbox.EmailOutboxRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.stream.StreamListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;

@Component
@Slf4j
public class MailStreamConsumer implements StreamListener<String, MapRecord<String, String, String>> {

    private final EmailSender emailSender;
    private final ObjectMapper objectMapper;
    private final StringRedisTemplate redisTemplate;
    private final EmailOutboxRepository emailOutboxRepository;

    public MailStreamConsumer(
            final EmailSender emailSender,
            final ObjectMapper objectMapper,
            final StringRedisTemplate redisTemplate,
            EmailOutboxRepository emailOutboxRepository
    ) {
        this.emailSender = emailSender;
        this.objectMapper = objectMapper;
        this.redisTemplate = redisTemplate;
        this.emailOutboxRepository = emailOutboxRepository;
    }

    @SneakyThrows
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onMessage(final MapRecord<String, String, String> message) {
        String messageBody = message.getValue()
                .get("message");
        EmailStreamMessage emailMessage = objectMapper.readValue(messageBody, EmailStreamMessage.class);
        String duplicateCheckKey = emailMessage.getDuplicateKey();

        try {
            if (!isAlreadyLocked(duplicateCheckKey)) {
                log.info("이미 처리된 알림이어서 생략 : " + duplicateCheckKey);
                ack(message);
                return;
            }

            emailSender.sendMail(emailMessage.getRecipientEmails(), emailMessage.getSubject(), emailMessage.getBody());
        } catch (Exception e) {
            unlock(duplicateCheckKey);

            e.printStackTrace();
            throw e;
        }

        extendAlreadySentLock(duplicateCheckKey);
        ack(message);
        emailOutboxRepository.deleteById(emailMessage.getOutboxId());
    }

    private void unlock(String duplicateCheckKey) {
        redisTemplate.delete(duplicateCheckKey);
    }

    private void extendAlreadySentLock(String duplicateCheckKey) {
        redisTemplate.opsForValue()
                .set(duplicateCheckKey, "DONE", Duration.ofDays(1));
    }

    private boolean isAlreadyLocked(String key) {
        return Boolean.TRUE.equals(redisTemplate.opsForValue()
                .setIfAbsent(key, "DONE", Duration.ofSeconds(60)));
    }

    private void ack(final MapRecord<String, String, String> message) {
        redisTemplate.opsForStream()
                .acknowledge(
                        RedisStreamKey.EMAIL_STREAM_KEY.getString(),
                        RedisStreamKey.EMAIL_GROUP_KEY.getString(),
                        message.getId()
                );
    }
}
