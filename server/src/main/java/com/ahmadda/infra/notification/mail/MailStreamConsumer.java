package com.ahmadda.infra.notification.mail;

import com.ahmadda.infra.notification.mail.dto.EmailStreamMessage;
import com.ahmadda.infra.notification.mail.mq.RedisStreamKey;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.stream.StreamListener;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@Slf4j
public class MailStreamConsumer implements StreamListener<String, MapRecord<String, String, String>> {

    private final EmailSender emailSender;
    private final ObjectMapper objectMapper;
    private final StringRedisTemplate redisTemplate;

    public MailStreamConsumer(
            final EmailSender emailSender,
            final ObjectMapper objectMapper,
            final StringRedisTemplate redisTemplate
    ) {
        this.emailSender = emailSender;
        this.objectMapper = objectMapper;
        this.redisTemplate = redisTemplate;
    }

    @SneakyThrows
    @Override
    public void onMessage(final MapRecord<String, String, String> message) {
        String messageBody = message.getValue()
                .get("message");
        EmailStreamMessage emailMessage = objectMapper.readValue(messageBody, EmailStreamMessage.class);
        Long mailSendId = getMailSendId(emailMessage);
        String duplicateCheckKey = "mail:processed:" + mailSendId;

        try {
            if (lockWithExpireAtomic(duplicateCheckKey)) {
                ack(message);
                return;
            }

            emailSender.sendMail(emailMessage.recipientEmails(), emailMessage.subject(), emailMessage.body());

            extendAlreadySentLock(mailSendId);
            ack(message);
        } catch (Exception e) {
            redisTemplate.delete(duplicateCheckKey);
        }
    }

    private void extendAlreadySentLock(Long mailSendId) {
        redisTemplate.opsForValue()
                .set(String.valueOf(mailSendId), "DONE", Duration.ofDays(1));
    }

    private Long getMailSendId(EmailStreamMessage emailMessage) {
        return emailMessage.sendId();
    }

    private boolean lockWithExpireAtomic(String key) {
        return Boolean.TRUE.equals(redisTemplate.opsForValue()
                .setIfAbsent(key, "DONE", Duration.ofMinutes(5)));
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
