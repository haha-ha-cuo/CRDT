package com.crdtsever.admin.controller.vo;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ShareLinkCreateReqVO {
    private String role;
    private Instant expiresAt;
}
