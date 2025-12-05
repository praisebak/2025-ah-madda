package com.ahmadda.infra.redis;

import com.ahmadda.infra.notification.mail.MailStreamConsumer;
import com.ahmadda.infra.notification.mail.mq.RedisStreamKey;
import lombok.RequiredArgsConstructor;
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
import org.springframework.data.redis.stream.Subscription;

import java.time.Duration;
import java.util.UUID;

@Configuration
@RequiredArgsConstructor
public class RedisStreamConfig {

    private final StringRedisTemplate redisTemplate;

    @Bean
    public Subscription emailSubscription(
            RedisConnectionFactory factory,
            MailStreamConsumer mailStreamConsumer
    ) {
        String groupName = "group-email";
        String streamKey = RedisStreamKey.EMAIL_STREAM_KEY.getString();
        createGroupIfNotExists(streamKey, groupName);

        var options = StreamMessageListenerContainer.StreamMessageListenerContainerOptions
                .builder()
                .pollTimeout(Duration.ofSeconds(10))
                .serializer(new StringRedisSerializer())
                .build();

        StreamMessageListenerContainer<String, MapRecord<String, String, String>> container =
                StreamMessageListenerContainer.create(factory, options);

        String consumerName = "consumer-" + UUID.randomUUID()
                .toString()
                .substring(0, 8);

        var subscription = container.receive(
                Consumer.from(groupName, consumerName),
                StreamOffset.create(streamKey, ReadOffset.lastConsumed()),
                mailStreamConsumer
        );

        container.start();

        return subscription;
    }

    private void createGroupIfNotExists(String streamKey, String groupName) {
        try {
            redisTemplate.opsForStream()
                    .createGroup(streamKey, ReadOffset.from("0"), groupName);
        } catch (Exception e) {
            if (e.getCause() == null || !e.getCause()
                    .getMessage()
                    .contains("BUSYGROUP")) {
                throw e;
            }
        }
    }
}
