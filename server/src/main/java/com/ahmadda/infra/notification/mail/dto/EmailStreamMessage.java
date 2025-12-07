package com.ahmadda.infra.notification.mail.dto;

import lombok.Getter;

import java.util.List;

@Getter
public class EmailStreamMessage {

    private final List<String> recipientEmails;
    private final String subject;
    private final String body;
    private final Long outboxId;
    private final String duplicateKey;

    public EmailStreamMessage(
            List<String> recipientEmails,
            String subject,
            String body,
            Long outboxId,
            String duplicateKey
    ) {
        this.recipientEmails = recipientEmails;
        this.subject = subject;
        this.body = body;
        this.outboxId = outboxId;
        this.duplicateKey = duplicateKey;
    }
}
