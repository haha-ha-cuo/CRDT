package com.crdtsever.user.repository.dataobject;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserSessionDO {
    private String userId;
    @ToString.Exclude private String tokenDigest;
    private long expiresAt;
}
