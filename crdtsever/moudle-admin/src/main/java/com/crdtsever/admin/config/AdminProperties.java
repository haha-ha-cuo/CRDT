package com.crdtsever.admin.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("crdt.admin")
public record AdminProperties(Duration documentTokenTtl, String nodeServiceToken) {
    public AdminProperties {
        if (documentTokenTtl == null || documentTokenTtl.toMillis() < 1) {
            throw new IllegalArgumentException("crdt.admin.document-token-ttl 至少为 1ms");
        }
    }

    @Override
    public String toString() {
        return "AdminProperties[documentTokenTtl=" + documentTokenTtl + "]";
    }
}
