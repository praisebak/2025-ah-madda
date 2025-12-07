package com.ahmadda.infra.notification.mail.mq;

import java.util.List;

public record EmailMessage(
        List<String> recipientEmails,
        String subject,
        String body,
        Long outboxId,
        String duplicateKey
) {

}
