package com.ahmadda.infra.notification.mail.mq;

import lombok.Getter;

@Getter
public enum RedisStreamKey {

    EMAIL_STREAM_KEY("stream:mail"),
    EMAIL_GROUP_KEY("group:mail"),
    EMAIL_DUPLICATE_CHECK_PREFIX("mail:processed:");

    private final String string;

    RedisStreamKey(String string) {
        this.string = string;
    }
}
