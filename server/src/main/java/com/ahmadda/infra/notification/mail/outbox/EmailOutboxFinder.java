package com.ahmadda.infra.notification.mail.outbox;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@RequiredArgsConstructor
@Service
public class EmailOutboxFinder {

    private static final int SOFT_LOCK_TTL_MINUTES = 5;

    private final EmailOutboxRepository emailOutboxRepository;

    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    public List<EmailOutbox> getEmailOutboxes() {
        LocalDateTime threshold = LocalDateTime.now()
                .minusMinutes(SOFT_LOCK_TTL_MINUTES);

        return emailOutboxRepository.findAndLockExpiredOutboxes(threshold);
    }
}
