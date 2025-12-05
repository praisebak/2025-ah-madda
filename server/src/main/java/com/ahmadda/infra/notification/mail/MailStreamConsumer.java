package com.ahmadda.infra.notification.mail;

import com.ahmadda.infra.notification.mail.dto.EmailStreamMessage;
import com.ahmadda.infra.notification.mail.mq.RedisStreamKey;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.stream.StreamListener;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class MailStreamConsumer implements StreamListener<String, MapRecord<String, String, String>> {

    private final EmailSender emailSender;
    private final ObjectMapper objectMapper;
    private final StringRedisTemplate redisTemplate;

    public MailStreamConsumer(EmailSender emailSender, ObjectMapper objectMapper, StringRedisTemplate redisTemplate) {
        this.emailSender = emailSender;
        this.objectMapper = objectMapper;
        this.redisTemplate = redisTemplate;
    }

    @Override
    public void onMessage(MapRecord<String, String, String> message) {
        try {
            var messageBody = message.getValue()
                    .get("message");
            var emailMessage = objectMapper.readValue(messageBody, EmailStreamMessage.class);

            emailSender.sendMail(emailMessage.recipientEmails(), emailMessage.subject(), emailMessage.body());

            //재시도 막기 로직

            //ack가 유실되면
            redisTemplate.opsForStream()
                    .acknowledge(
                            RedisStreamKey.EMAIL_STREAM_KEY.getString(),
                            RedisStreamKey.EMAIL_GROUP_KEY.getString(),
                            message.getId()
                    );


        } catch (Exception ignore) {

        }
    }
}
