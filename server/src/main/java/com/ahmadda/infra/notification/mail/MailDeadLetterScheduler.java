package com.ahmadda.infra.notification.mail;

import com.ahmadda.infra.notification.mail.dto.EmailStreamMessage;
import com.ahmadda.infra.notification.mail.mq.RedisStreamKey;
import com.ahmadda.infra.notification.mail.outbox.EmailOutboxRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.PendingMessage;
import org.springframework.data.redis.connection.stream.PendingMessages;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class MailDeadLetterScheduler {

    private static final String GROUP_NAME = "group-email";
    private static final String SCHEDULER_CONSUMER_NAME = "dlq-processor";
    private static final int MAX_RETRY_COUNT = 3;
    private static final String STREAM_KEY = RedisStreamKey.EMAIL_STREAM_KEY.getString();

    private final MailStreamConsumer mailStreamConsumer;
    private final StringRedisTemplate redisTemplate;
    private final MailDeadLetterRepository deadLetterRepository;
    private final ObjectMapper objectMapper;
    private final EmailOutboxRepository emailOutboxRepository;

    @Scheduled(fixedDelay = 60000)
    public void processPendingMessages() {
        PendingMessages pendingMessages = redisTemplate.opsForStream()
                .pending(STREAM_KEY, GROUP_NAME, Range.unbounded(), 10);

        if (pendingMessages.isEmpty()) {
            return;
        }

        for (PendingMessage pendingMessage : pendingMessages) {
            processPendingMessage(pendingMessage);
        }
    }

    private void processPendingMessage(final PendingMessage pendingMessage) {
        if (pendingMessage.getTotalDeliveryCount() >= MAX_RETRY_COUNT) {
            handleDeadLetter(pendingMessage);
            return;
        }

        int totalDeliveryCount = (int) pendingMessage.getTotalDeliveryCount();
        claimMessages(pendingMessage, totalDeliveryCount);

        log.info(
                "메시지 재시도 처리 (Count: {}): ID={}",
                totalDeliveryCount,
                pendingMessage.getId()
        );
    }

    private void claimMessages(PendingMessage pendingMessage, int totalDeliveryCount) {
        List<MapRecord<String, Object, Object>> claimMessage = redisTemplate.opsForStream()
                .claim(
                        STREAM_KEY,
                        GROUP_NAME,
                        SCHEDULER_CONSUMER_NAME,
                        Duration.ofSeconds(10),
                        pendingMessage.getId()
                );

        for (MapRecord<String, Object, Object> message : claimMessage) {
            consumeAndRecordDeadLetter(totalDeliveryCount, message);
        }
    }

    private void consumeAndRecordDeadLetter(int totalDeliveryCount, MapRecord<String, Object, Object> message) {
        MapRecord<String, String, String> convertRecord = convertRecord(message);
        EmailStreamMessage emailMessage = null;

        try {
            emailMessage = parseEmailStreamMessage(message);
            mailStreamConsumer.onMessage(convertRecord);
        } catch (Exception e) {
            emailOutboxRepository.deleteById(emailMessage.getOutboxId());

            deadLetterRepository.save(
                    MailDeadLetter.create(
                            e.getMessage(),
                            Arrays.stream(e.getStackTrace())
                                    .map(StackTraceElement::toString)
                                    .collect(Collectors.joining()),
                            String.valueOf(message.getId()),
                            emailMessage.getSubject(),
                            emailMessage.getBody(),
                            emailMessage.getOutboxId(),
                            totalDeliveryCount
                    ));
        }
    }

    private MapRecord<String, String, String> convertRecord(MapRecord<String, Object, Object> source) {
        Map<String, String> stringMap = new HashMap<>();
        for (Map.Entry<Object, Object> entry : source.getValue()
                .entrySet()) {
            Object k = entry.getKey();
            Object v = entry.getValue();
            stringMap.put(String.valueOf(k), String.valueOf(v));
        }

        return StreamRecords.newRecord()
                .in(Objects.requireNonNull(source.getStream()))
                .ofMap(stringMap)
                .withId(source.getId());
    }

    private void handleDeadLetter(final PendingMessage pendingMessage) {
        try {
            List<MapRecord<String, Object, Object>> records = redisTemplate.opsForStream()
                    .range(STREAM_KEY, Range.just(pendingMessage.getIdAsString()));

            if (records != null && !records.isEmpty()) {
                MapRecord<String, Object, Object> messageRecord = records.getFirst();
                String messageId = messageRecord.getId()
                        .toString();
                EmailStreamMessage emailMessage = parseEmailStreamMessage(messageRecord);

                deadLetterRepository.save(MailDeadLetter.createManualDeadLetter(
                        messageId,
                        emailMessage.getSubject(),
                        emailMessage.getBody(),
                        emailMessage.getOutboxId()
                ));


            }

            redisTemplate.opsForStream()
                    .acknowledge(STREAM_KEY, GROUP_NAME, pendingMessage.getId());

            redisTemplate.opsForStream()
                    .delete(STREAM_KEY, pendingMessage.getId());


        } catch (Exception e) {
            log.error("DLQ 처리 중 에러 발생", e);
        }
    }

    @SneakyThrows
    private EmailStreamMessage parseEmailStreamMessage(MapRecord<String, Object, Object> messageRecord) {
        String message = (String) messageRecord.getValue()
                .get("message");

        return objectMapper.readValue(message, EmailStreamMessage.class);
    }
}
