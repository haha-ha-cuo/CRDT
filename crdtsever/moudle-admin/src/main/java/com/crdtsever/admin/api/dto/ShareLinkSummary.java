package com.crdtsever.admin.api.dto;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ShareLinkSummary {
    private String linkId;
    private String role;
    private Instant createdAt;
    private Instant expiresAt;
}
