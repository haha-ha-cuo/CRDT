package com.crdtsever.admin.controller.vo;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ShareLinkSettingsReqVO {
    private String linkId;
    private String scope;
    private String role;
    private Instant expiresAt;
    private boolean reset;
}
