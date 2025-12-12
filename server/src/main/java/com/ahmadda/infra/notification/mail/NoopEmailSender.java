package com.ahmadda.infra.notification.mail;

import lombok.extern.slf4j.Slf4j;

import java.util.List;

@Slf4j
public class NoopEmailSender implements EmailSender {

    @Override
    public void sendMail(final List<String> recipientEmails, final String subject, final String body) {
//        throw new RuntimeException("테스트");
        log.info("[Noop Email] recipientEmails: {}, subject: {}, body: {}", recipientEmails, subject, body);
    }
}
