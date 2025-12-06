package com.ahmadda.infra.lock;


import com.ahmadda.infra.notification.mail.outbox.EmailOutbox;
import com.ahmadda.infra.notification.mail.outbox.EmailOutboxRepository;
import com.ahmadda.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DistributeLockTest extends IntegrationTest {

    private final EmailOutboxRepository outboxRepository;

    public DistributeLockTest(final EmailOutboxRepository outboxRepository) {
        this.outboxRepository = outboxRepository;
    }

    @BeforeEach
    public void initiateData() {
        for (int i = 0; i < 100000; i++) {
            outboxRepository.save(EmailOutbox.createNow("이메일 아웃박스 제목", "이메일 아웃박스 내용"));
        }

    }

    @Test
    void 소프트_락_소요_시간을_측정한다() {

        //10만개 데이터를 적재한다


    }

    @Test
    void Redis_분산락_소요_시간을_측정한다() {

    }
}
