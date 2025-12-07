package com.ahmadda.learning.infra.notification;

import com.ahmadda.infra.notification.mail.EmailSender;
import com.ahmadda.infra.notification.mail.MailDeadLetterScheduler;
import com.ahmadda.infra.notification.mail.outbox.EmailMessagePublisher;
import com.ahmadda.support.LearningTest;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.PendingMessages;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.AssertionsForInterfaceTypes.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@LearningTest
@SpringBootTest(properties = "mail.scheduler.min-idle-time=0")
class MailDLQStreamTest {

    @Autowired
    private MailDeadLetterScheduler scheduler;

    @Autowired
    private EmailMessagePublisher publisher;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @MockitoSpyBean
    private EmailSender emailSender;

    @Test
    void 메시지_처리가_계속_실패하면_결국_DLQ로_가고_사라진다() throws InterruptedException {
        // 1. Consumer 실패 조작
        doThrow(new RuntimeException("SMTP 서버 다운"))
                .when(emailSender)
                .sendMail(any(), any(), any());

        // 2. 발행
        publisher.publishMailMessage(
                List.of("test@naver.com"), "Title", "Body", 1L,
                String.valueOf(UUID.fromString("test"))
        );

        // 3. Consumer가 읽어갈 때까지 대기 (Pending 상태 진입)
        Awaitility.await()
                .untilAsserted(() -> {
                    PendingMessages pending = redisTemplate.opsForStream()
                            .pending("stream:mail", "group-email", Range.unbounded(), 10);
                    assertThat(pending).hasSize(1);
                    assertThat(pending.get(0)
                            .getTotalDeliveryCount()).isEqualTo(1);
                });

        // 4. 재시도 (XCLAIM) 시도
        scheduler.processPendingMessages();

        PendingMessages pendingAfterFirstRun = redisTemplate.opsForStream()
                .pending("stream:mail", "group-email", Range.unbounded(), 10);

        System.out.println("현재 카운트: " + pendingAfterFirstRun.get(0)
                .getTotalDeliveryCount());

        assertThat(pendingAfterFirstRun.get(0)
                .getTotalDeliveryCount()).isEqualTo(2);
    }
}
