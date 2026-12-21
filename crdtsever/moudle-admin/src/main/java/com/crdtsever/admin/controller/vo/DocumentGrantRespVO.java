package com.crdtsever.admin.controller.vo;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DocumentGrantRespVO {
    @ToString.Exclude private String documentToken;
    private String userId;
    private String role;
    private Instant expiresAt;
}
