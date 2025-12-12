package com.ahmadda.infra.notification.mail;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MailDeadLetterRepository extends JpaRepository<MailDeadLetter, Long> {

    List<MailDeadLetter> findAllByDeadLetterStatus(DeadLetterStatus deadLetterStatus);
}
