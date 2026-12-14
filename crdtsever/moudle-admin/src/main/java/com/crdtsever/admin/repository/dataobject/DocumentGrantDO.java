package com.crdtsever.admin.repository.dataobject;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DocumentGrantDO {
    @ToString.Exclude private String tokenDigest;
    private String linkId;
    private String userId;
    private long expiresAt;
}
