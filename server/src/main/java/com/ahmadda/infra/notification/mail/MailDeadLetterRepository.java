package com.ahmadda.infra.notification.mail;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MailDeadLetterRepository extends JpaRepository<MailDeadLetter, Long> {

}
