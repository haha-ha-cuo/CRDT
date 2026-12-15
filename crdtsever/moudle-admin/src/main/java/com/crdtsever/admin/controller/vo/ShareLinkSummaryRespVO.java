package com.crdtsever.admin.controller.vo;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ShareLinkSummaryRespVO {
    private String linkId;
    private String role;
    private Instant createdAt;
    private Instant expiresAt;
}
