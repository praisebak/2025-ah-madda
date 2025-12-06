package com.ahmadda.infra.notification.mail.outbox;

import com.ahmadda.infra.notification.mail.mq.EmailMessage;
import com.ahmadda.infra.notification.mail.mq.RedisStreamKey;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class EmailMessagePublisher {

    private static final RedisStreamKey STREAM_KEY = RedisStreamKey.EMAIL_STREAM_KEY;

    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;

    @SneakyThrows
    public void publishMailMessage(
            final List<String> recipientEmails, final String subject, final String body,
            Long sendId
    ) {
        var emailMessage = new EmailMessage(recipientEmails, subject, body, sendId);
        String jsonString = objectMapper.writeValueAsString(emailMessage);

        redisTemplate.opsForStream()
                .add(STREAM_KEY.getString(), Collections.singletonMap("message", jsonString));
    }
}
