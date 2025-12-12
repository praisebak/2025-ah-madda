package com.ahmadda.infra.notification.mail;

import com.ahmadda.domain.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class MailDeadLetter extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String exceptionMessage;

    @Column(nullable = false, columnDefinition = "LONGTEXT")
    private String stackTrace;

    @Column(nullable = false)
    private String messageId;

    @Column(nullable = false)
    private String subject;

    @Column(nullable = false, columnDefinition = "LONGTEXT")
    private String body;

    @OneToMany(mappedBy = "mailDeadLetter", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<MailDeadLetterRecipient> recipients = new ArrayList<>();

    private Integer retryCount;

    private DeadLetterStatus deadLetterStatus;

    @Column(nullable = false)
    private Long sendId;

    private String duplicateKey;

    public static MailDeadLetter createManualDeadLetter(
            final String messageId,
            final String subject,
            final String body,
            final Long sendId,
            final List<String> recipientEmails
    ) {
        MailDeadLetter deadLetter = new MailDeadLetter(
                null,
                "",
                "",
                messageId,
                subject,
                body,
                new ArrayList<>(),
                -1,
                DeadLetterStatus.MANUAL_WAIT,
                sendId,
                java.util.UUID.randomUUID()
                        .toString()
        );
        deadLetter.addRecipients(recipientEmails);
        return deadLetter;
    }

    public static MailDeadLetter create(
            final String exceptionMessage,
            final String stackTrace,
            final String messageId,
            final String subject,
            final String body,
            final Long sendId,
            final Integer retryCount,
            final List<String> recipientEmails
    ) {
        MailDeadLetter deadLetter = new MailDeadLetter(
                null,
                exceptionMessage,
                stackTrace,
                messageId,
                subject,
                body,
                new ArrayList<>(),
                retryCount,
                DeadLetterStatus.RETRYABLE,
                sendId,
                java.util.UUID.randomUUID()
                        .toString()
        );
        deadLetter.addRecipients(recipientEmails);
        return deadLetter;
    }

    public List<String> getRecipientEmails() {
        return recipients.stream()
                .map(MailDeadLetterRecipient::getRecipientEmail)
                .toList();
    }

    private void addRecipients(final List<String> emails) {
        if (emails == null) {
            return;
        }
        emails.stream()
                .filter(email -> email != null && !email.isBlank())
                .forEach(email -> this.recipients.add(MailDeadLetterRecipient.create(this, email.trim())));
    }
}
