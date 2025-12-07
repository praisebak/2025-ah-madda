package com.ahmadda.infra.notification.mail;

import com.ahmadda.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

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

    private Integer retryCount;

    private DeadLetterStatus deadLetterStatus;

    @Column(nullable = false)
    private Long sendId;

    public static MailDeadLetter createManualDeadLetter(
            final String messageId,
            final String subject,
            final String body,
            final Long sendId
    ) {
        return new MailDeadLetter(
                null,
                "",
                "",
                messageId,
                subject,
                body,
                0,
                DeadLetterStatus.MANUAL_WAIT,
                sendId
        );
    }

    public static MailDeadLetter create(
            final String exceptionMessage,
            final String stackTrace,
            final String messageId,
            final String subject,
            final String body,
            final Long sendId,
            final Integer retryCount
    ) {
        return new MailDeadLetter(
                null,
                exceptionMessage,
                stackTrace,
                messageId,
                subject,
                body,
                retryCount,
                DeadLetterStatus.RETRYABLE,
                sendId
        );
    }
}
