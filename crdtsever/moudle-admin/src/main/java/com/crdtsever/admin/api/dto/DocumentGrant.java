package com.crdtsever.admin.api.dto;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DocumentGrant {
    @ToString.Exclude private String documentToken;
    private String userId;
    private String role;
    private Instant expiresAt;
}
