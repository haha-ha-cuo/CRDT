package com.crdtsever.admin.controller.vo;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ShareLinkRespVO {
    private String linkId;
    private String scope;
    @ToString.Exclude private String token;
    private String role;
    private Instant expiresAt;
}
