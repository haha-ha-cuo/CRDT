package com.crdtsever.admin.config;

import java.time.Duration;
import lombok.Data;
import lombok.ToString;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("crdt.admin")
@Data
public class AdminProperties {
    private final Duration documentTokenTtl;
    @ToString.Exclude private final String nodeServiceToken;

    public AdminProperties(Duration documentTokenTtl, String nodeServiceToken) {
        if (documentTokenTtl == null || documentTokenTtl.toMillis() < 1) {
            throw new IllegalArgumentException("crdt.admin.document-token-ttl 至少为 1ms");
        }
        this.documentTokenTtl = documentTokenTtl;
        this.nodeServiceToken = nodeServiceToken;
    }
}
