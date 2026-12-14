package com.crdtsever.user.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("crdt.user")
public record UserProperties(Duration tokenTtl) {
    public UserProperties {
        if (tokenTtl == null || tokenTtl.toMillis() < 1) {
            throw new IllegalArgumentException("crdt.user.token-ttl 至少为 1ms");
        }
    }
}
