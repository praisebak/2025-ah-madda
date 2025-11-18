package com.ahmadda.infra.notification.mail.outbox;

import com.ahmadda.application.lock.DistributedLockKeeper;
import com.ahmadda.infra.notification.mail.EmailSender;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Component
public class EmailOutboxScheduler {

    private final EmailSender emailSender;
    private final EmailOutboxRepository emailOutboxRepository;
    private final EmailOutboxRecipientRepository emailOutboxRecipientRepository;
    private final DistributedLockKeeper distributedLockKeeper;
    private final EmailOutboxFinder emailOutboxFinder;

    public EmailOutboxScheduler(
            @Qualifier("failoverEmailSender") final EmailSender emailSender,
            final EmailOutboxRepository emailOutboxRepository,
            final EmailOutboxRecipientRepository emailOutboxRecipientRepository,
            final DistributedLockKeeper distributedLockKeeper,
            final EmailOutboxFinder emailOutboxFinder
    ) {
        this.emailSender = emailSender;
        this.emailOutboxRepository = emailOutboxRepository;
        this.emailOutboxRecipientRepository = emailOutboxRecipientRepository;
        this.distributedLockKeeper = distributedLockKeeper;
        this.emailOutboxFinder = emailOutboxFinder;
    }

    @Transactional
    @Scheduled(fixedRate = 60 * 1000)
    public void resendFailedEmails() {
        List<EmailOutbox> failedOutboxes = emailOutboxFinder.getEmailOutboxes();

        Set<Long> outboxDeleteIds = new HashSet<>();
        Set<Long> processedOutboxIds = new HashSet<>();

        for (EmailOutbox outbox : failedOutboxes) {
            distributedLockKeeper.executeWithLock(
                    "ALARM_OUTBOX_LOCK" + outbox.getId(), 60, 60, () -> {
                        List<EmailOutboxRecipient> recipients =
                                emailOutboxRecipientRepository.findAllByEmailOutboxId(outbox.getId());

                        if (recipients.isEmpty()) {
                            outboxDeleteIds.add(outbox.getId());
                            return;
                        }

                        List<String> recipientEmails = recipients.stream()
                                .map(EmailOutboxRecipient::getRecipientEmail)
                                .toList();
                        emailSender.sendEmails(recipientEmails, outbox.getSubject(), outbox.getBody());
                        processedOutboxIds.add(outbox.getId());
                    }
            );
        }

        if (!processedOutboxIds.isEmpty()) {
            emailOutboxRecipientRepository.deleteAllByEmailOutboxIdIn(processedOutboxIds);
        }

        outboxDeleteIds.addAll(processedOutboxIds);

        if (!outboxDeleteIds.isEmpty()) {
            emailOutboxRepository.deleteAllByIdInBatch(outboxDeleteIds);
        }
    }

    @Transactional
    @Scheduled(fixedRate = 60 * 1000)
    public void resendFailedEmails() {
        List<EmailOutbox> failedOutboxes = emailOutboxFinder.getEmailOutboxes();

        for (EmailOutbox outbox : failedOutboxes) {
            List<EmailOutboxRecipient> recipients =
                    emailOutboxRecipientRepository.findAllByEmailOutboxId(outbox.getId());

            if (recipients.isEmpty()) {
                emailOutboxRepository.delete(outbox);
                continue;
            }

            outbox.lock();

            List<String> recipientEmails = recipients.stream()
                    .map(EmailOutboxRecipient::getRecipientEmail)
                    .toList();
            emailSender.sendEmails(recipientEmails, outbox.getSubject(), outbox.getBody());
        }
    }
}
