package com.ahmadda.learning.infra.notification;

import com.ahmadda.infra.notification.mail.EmailSender;
import com.ahmadda.infra.notification.mail.outbox.EmailMessagePublisher;
import com.ahmadda.support.LearningTest;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.time.Duration;
import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;


@LearningTest
@Disabled
class MailStreamTest {

    @Autowired
    private EmailMessagePublisher emailMessagePublisher;

    @MockitoSpyBean
    private EmailSender emailSender;

    @Test
    void 메일_전송_메시지를_PUBLISH_하면_컨슈머가_메일을_전송한다() {
        List<String> recipientEmails = List.of("mail@naver.com", "mail2@naver.com");
        String subject = "subject";
        String body = "body";

        emailMessagePublisher.publishMailMessage(recipientEmails, subject, body, 1L, "duplicate-key");

        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .pollInterval(Duration.ofMillis(100))
                .untilAsserted(() -> {
                    verify(emailSender, times(1)).sendMail(
                            eq(recipientEmails),
                            eq(subject),
                            eq(body)
                    );
                });
    }
}
