package com.crdtsever.admin.repository.dataobject;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ShareLinkSummaryDO {
    private String linkId;
    private String role;
    private Instant createdAt;
    private Long expiresAt;
}
