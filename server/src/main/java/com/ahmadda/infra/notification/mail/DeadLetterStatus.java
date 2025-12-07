package com.ahmadda.infra.notification.mail;

import lombok.Getter;

@Getter
public enum DeadLetterStatus {
    RETRYABLE("retryable"),
    MANUAL_WAIT("manualWaitNeeded");

    private final String manualWaitNeeded;

    DeadLetterStatus(final String manualWaitNeeded) {
        this.manualWaitNeeded = manualWaitNeeded;
    }

}
