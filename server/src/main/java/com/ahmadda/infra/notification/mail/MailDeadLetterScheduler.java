package com.ahmadda.infra.notification.mail;

import com.ahmadda.infra.notification.mail.mq.RedisStreamKey;
import lombok.RequiredArgsConstructor;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class MailDeadLetterScheduler {

    private final MailStreamConsumer mailStreamConsumer;
    private final StringRedisTemplate redisTemplate;
    // private final DeadLetterRepository deadLetterRepository; // TODO DB 저장필요시

    private static final String STREAM_KEY = RedisStreamKey.EMAIL_STREAM_KEY.getString();
    private static final String GROUP_NAME = "group-email";
    private static final String SCHEDULER_CONSUMER_NAME = "dlq-processor";
    private static final int MAX_RETRY_COUNT = 3;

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

    private void processPendingMessage(PendingMessage pendingMessage) {
        if (pendingMessage.getTotalDeliveryCount() >= MAX_RETRY_COUNT) {
            handleDeadLetter(pendingMessage);
            return;
        }

        claimMessages(pendingMessage);

        log.info(
                "메시지 재시도 처리 (Count: {}): ID={}",
                pendingMessage.getTotalDeliveryCount(),
                pendingMessage.getId()
        );
    }

    private void claimMessages(PendingMessage pendingMessage) {
        List<MapRecord<String, Object, Object>> claimMessage = redisTemplate.opsForStream()
                .claim(
                        STREAM_KEY,
                        GROUP_NAME,
                        SCHEDULER_CONSUMER_NAME,
                        Duration.ofSeconds(10),
                        pendingMessage.getId()
                );

        for (MapRecord<String, Object, Object> message : claimMessage) {
            MapRecord<String, String, String> convertRecord = convertRecord(message);
            mailStreamConsumer.onMessage(convertRecord);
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
                .in(source.getStream())
                .ofMap(stringMap)
                .withId(source.getId());
    }

    private void handleDeadLetter(PendingMessage pendingMessage) {
        try {
            List<MapRecord<String, Object, Object>> records = redisTemplate.opsForStream()
                    .range(STREAM_KEY, Range.just(pendingMessage.getIdAsString()));

            if (records != null && !records.isEmpty()) {
                MapRecord<String, Object, Object> record = records.get(0);
                String payload = (String) record.getValue()
                        .get("message");

                log.error("🚨 메시지 최종 사망 (DLQ 이동): ID={}, Payload={}", pendingMessage.getId(), payload);

                //TODO DB에 저장 // 추후에 백오피스단에서 재전송하는 기능을 구현할것
                // deadLetterRepository.save(new DeadLetter(payload, "Max Retry Exceeded"));
            }

            redisTemplate.opsForStream()
                    .acknowledge(STREAM_KEY, GROUP_NAME, pendingMessage.getId());

            redisTemplate.opsForStream()
                    .delete(STREAM_KEY, pendingMessage.getId());

        } catch (Exception e) {
            log.error("DLQ 처리 중 에러 발생", e);
        }
    }
}
