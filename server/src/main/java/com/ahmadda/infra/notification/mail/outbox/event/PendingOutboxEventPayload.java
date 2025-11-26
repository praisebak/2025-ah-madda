package com.ahmadda.infra.notification.mail.outbox.event;

import java.util.List;

public record PendingOutboxEventPayload(
        Long outboxId,
        List<String> recipientEmails,
        String subject,
        String body
) {

}
