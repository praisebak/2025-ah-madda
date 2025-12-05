package com.ahmadda.infra.notification.mail.outbox;

import com.ahmadda.infra.notification.mail.EmailSender;
import com.ahmadda.infra.notification.mail.mq.EmailMessage;
import com.ahmadda.infra.notification.mail.mq.RedisStreamKey;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Collections;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class EmailMessagePublisher implements EmailSender {

    private static final RedisStreamKey STREAM_KEY = RedisStreamKey.EMAIL_STREAM_KEY;

    private final EmailOutboxRepository emailOutboxRepository;
    private final EmailOutboxRecipientRepository emailOutboxRecipientRepository;

    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void sendMail(final List<String> recipientEmails, final String subject, final String body) {
        var outbox = EmailOutbox.createNow(subject, body);
        var recipients = recipientEmails.stream()
                .map(email -> EmailOutboxRecipient.create(outbox, email))
                .toList();
        emailOutboxRepository.save(outbox);
        emailOutboxRecipientRepository.saveAll(recipients);

        registerAfterCommitSend(recipientEmails, subject, body);
    }

    @SneakyThrows
    public void publishMailMessage(final List<String> recipientEmails, final String subject, final String body) {
        var emailMessage = new EmailMessage(recipientEmails, subject, body);
        String jsonString = objectMapper.writeValueAsString(emailMessage);

        redisTemplate.opsForStream()
                .add(STREAM_KEY.getString(), Collections.singletonMap("message", jsonString));
    }

    private void registerAfterCommitSend(final List<String> recipientEmails, final String subject, final String body) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                publishMailMessage(recipientEmails, subject, body);
            }
        });
    }
}
