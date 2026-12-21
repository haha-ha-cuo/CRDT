package com.crdtsever.admin.repository.dataobject;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DocumentShareLinkDO {
    private String linkId;
    private String scope;
    private String documentId;
    private String creatorId;
    @ToString.Exclude private String tokenDigest;
    private String role;
    private Long expiresAt;
}
