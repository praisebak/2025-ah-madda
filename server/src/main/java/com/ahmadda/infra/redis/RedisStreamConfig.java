package com.ahmadda.infra.redis;

import com.ahmadda.infra.notification.mail.MailStreamConsumer;
import com.ahmadda.infra.notification.mail.mq.RedisStreamKey;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import org.springframework.data.redis.stream.StreamMessageListenerContainer;

import java.time.Duration;
import java.util.UUID;
import javax.annotation.PostConstruct;

@Configuration
@RequiredArgsConstructor
@Slf4j
public class RedisStreamConfig {

    private static final String STREAM_KEY = RedisStreamKey.EMAIL_STREAM_KEY.getString();
    private static final String GROUP_KEY = RedisStreamKey.EMAIL_GROUP_KEY.getString();

    private final StringRedisTemplate redisTemplate;

    @PostConstruct
    public void init() {
        try {
            redisTemplate.opsForStream()
                    .createGroup(STREAM_KEY, ReadOffset.latest(), GROUP_KEY);

        } catch (Exception e) {
            Throwable cause = e.getCause();

            if (cause != null && cause.getMessage()
                    .contains("BUSYGROUP")) {
                log.info("이미 존재하는 그룹입니다 (정상): {}", GROUP_KEY);
                return;
            }

            if (e.getMessage()
                    .contains("no such key") ||
                    (cause != null && cause.getMessage()
                            .contains("no such key"))) {
                log.warn("스트림 키가 없어 그룹 생성 건너뜀 (Producer가 생성 예정): {}", STREAM_KEY);
                return;
            }

            log.error("그룹 생성 중 알 수 없는 에러 발생", e);
            throw e;
        }
    }

    @Bean
    public StreamMessageListenerContainer<String, MapRecord<String, String, String>> emailStreamContainer(
            RedisConnectionFactory factory,
            MailStreamConsumer mailStreamConsumer
    ) {
        var options = StreamMessageListenerContainer.StreamMessageListenerContainerOptions
                .builder()
                .pollTimeout(Duration.ofSeconds(10))
                .serializer(new StringRedisSerializer())
                .errorHandler(t -> {
                    if (t.getMessage() != null && t.getMessage()
                            .contains("UNBLOCKED")) {
                        return;
                    }
                    log.error("Unexpected error in Stream polling", t);
                })
                .build();

        StreamMessageListenerContainer<String, MapRecord<String, String, String>> container =
                StreamMessageListenerContainer.create(factory, options);

        String consumerName = "consumer-" + UUID.randomUUID()
                .toString()
                .substring(0, 8);

        container.receive(
                Consumer.from(GROUP_KEY, consumerName),
                StreamOffset.create(STREAM_KEY, ReadOffset.lastConsumed()),
                mailStreamConsumer
        );

        container.start();

        return container;
    }
}
