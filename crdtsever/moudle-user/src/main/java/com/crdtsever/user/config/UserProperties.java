package com.crdtsever.user.config;

import java.time.Duration;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("crdt.user")
@Data
public class UserProperties {
    private final Duration tokenTtl;

    public UserProperties(Duration tokenTtl) {
        if (tokenTtl == null || tokenTtl.toMillis() < 1) {
            throw new IllegalArgumentException("crdt.user.token-ttl 至少为 1ms");
        }
        this.tokenTtl = tokenTtl;
    }
}
