package com.ahmadda.application;

import com.ahmadda.common.exception.NotFoundException;
import com.ahmadda.infra.notification.mail.DeadLetterStatus;
import com.ahmadda.infra.notification.mail.MailDeadLetter;
import com.ahmadda.infra.notification.mail.MailDeadLetterRepository;
import com.ahmadda.infra.notification.mail.outbox.EmailMessagePublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MailDeadLetterService {

    private final MailDeadLetterRepository mailDeadLetterRepository;
    private final EmailMessagePublisher emailMessagePublisher;

    public List<MailDeadLetter> getAll() {
        return mailDeadLetterRepository.findAll();
    }

    public MailDeadLetter getOne(final Long id) {
        return mailDeadLetterRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("MailDeadLetter not found id: " + id));
    }

    @Transactional
    public void delete(final Long id) {
        if (!mailDeadLetterRepository.existsById(id)) {
            throw new NotFoundException("MailDeadLetter not found id: " + id);
        }
        mailDeadLetterRepository.deleteById(id);
    }

    @Transactional
    public void retry(final Long id) {
        MailDeadLetter deadLetter = getOne(id);

        if (deadLetter.getDeadLetterStatus() != DeadLetterStatus.MANUAL_WAIT) {
            throw new IllegalArgumentException("수동 재시도 가능한 상태가 아닙니다. 현재 상태: " + deadLetter.getDeadLetterStatus());
        }

        List<String> recipientEmails = deadLetter.getRecipientEmails();

        if (recipientEmails.isEmpty()) {
            throw new IllegalStateException("수신자 정보를 찾을 수 없습니다.");
        }

        emailMessagePublisher.publishMailMessage(
                recipientEmails,
                deadLetter.getSubject(),
                deadLetter.getBody(),
                deadLetter.getSendId(),
                deadLetter.getDuplicateKey()
        );

        log.info(
                "메일 데드레터 재시도 요청: ID={}, SendID={}, Recipients={}",
                id, deadLetter.getSendId(), recipientEmails.size()
        );
    }

    @Transactional
    public int retryAll() {
        List<MailDeadLetter> retryableDeadLetters = mailDeadLetterRepository
                .findAllByDeadLetterStatus(DeadLetterStatus.RETRYABLE);

        int successCount = 0;
        for (MailDeadLetter deadLetter : retryableDeadLetters) {
            try {
                retry(deadLetter.getId());
                successCount++;
            } catch (Exception e) {
                log.error("메일 데드레터 재시도 실패: ID={}, Error={}", deadLetter.getId(), e.getMessage(), e);
            }
        }

        log.info(
                "전체 메일 데드레터 재시도 완료: 총 {}개 중 {}개 성공",
                retryableDeadLetters.size(), successCount
        );

        return successCount;
    }
}

