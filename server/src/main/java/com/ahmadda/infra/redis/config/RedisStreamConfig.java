package com.ahmadda.infra.redis.config;

import com.ahmadda.infra.notification.mail.outbox.event.EmailStreamConsumer;
import com.ahmadda.infra.notification.mail.outbox.event.PendingOutboxEventPayload;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.stream.StreamMessageListenerContainer;
import org.springframework.data.redis.stream.Subscription;

import java.time.Duration;
import java.util.UUID;

@Configuration
public class RedisStreamConfig {

    private static final String STREAM_KEY = "email:outbox:stream";
    private static final String CONSUMER_GROUP = "email-group";

    @Bean
    public Subscription emailSubscription(
            final RedisConnectionFactory factory,
            final EmailStreamConsumer listener,
            final RedisTemplate<String, Object> redisTemplate
    ) {

        try {
            redisTemplate.opsForStream()
                    .createGroup(STREAM_KEY, CONSUMER_GROUP);
        } catch (Exception alreadyCreatedGroupIgnoredException) {
            
        }

        var options = StreamMessageListenerContainer.StreamMessageListenerContainerOptions
                .builder()
                .pollTimeout(Duration.ofSeconds(1))
                .targetType(PendingOutboxEventPayload.class)
                .build();

        var container = StreamMessageListenerContainer.create(factory, options);

        var subscription = container.receive(
                Consumer.from(CONSUMER_GROUP, "worker-" + UUID.randomUUID()),
                StreamOffset.create(STREAM_KEY, ReadOffset.lastConsumed()),
                listener
        );

        container.start();

        return subscription;
    }
}
