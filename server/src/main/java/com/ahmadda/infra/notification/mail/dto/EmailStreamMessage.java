package com.ahmadda.infra.notification.mail.dto;

import java.util.List;

public record EmailStreamMessage(
        List<String> recipientEmails,
        String subject,
        String body,
        Long sendId
) {

}
