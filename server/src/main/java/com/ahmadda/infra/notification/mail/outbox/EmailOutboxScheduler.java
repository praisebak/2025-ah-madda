package com.ahmadda.infra.notification.mail.outbox;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class EmailOutboxScheduler {

    private static final int SOFT_LOCK_TTL_MINUTES = 1;

    private final EmailOutboxRepository emailOutboxRepository;
    private final EmailOutboxRecipientRepository emailOutboxRecipientRepository;
    private final EmailMessagePublisher emailMessagePublisher;

    public EmailOutboxScheduler(
            final EmailOutboxRepository emailOutboxRepository,
            final EmailOutboxRecipientRepository emailOutboxRecipientRepository,
            EmailMessagePublisher emailMessagePublisher
    ) {
        this.emailOutboxRepository = emailOutboxRepository;
        this.emailOutboxRecipientRepository = emailOutboxRecipientRepository;
        this.emailMessagePublisher = emailMessagePublisher;
    }

    @Transactional
    @Scheduled(fixedRate = 60 * 1000)
    public void resendEmails() {
        List<EmailOutbox> failedOutboxes = emailOutboxRepository.findLimitedOutbox();

        for (EmailOutbox outbox : failedOutboxes) {
            List<EmailOutboxRecipient> recipients =
                    emailOutboxRecipientRepository.findAllByEmailOutboxId(outbox.getId());

            if (recipients.isEmpty()) {
                emailOutboxRepository.delete(outbox);
                continue;
            }

            List<String> recipientEmails = recipients.stream()
                    .map(EmailOutboxRecipient::getRecipientEmail)
                    .toList();

            emailMessagePublisher.publishMailMessage(
                    recipientEmails,
                    outbox.getSubject(),
                    outbox.getBody(),
                    outbox.getId(),
                    outbox.getIdempotencyKey()
            );
        }
    }
}
