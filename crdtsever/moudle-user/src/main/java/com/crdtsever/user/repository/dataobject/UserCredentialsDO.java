package com.crdtsever.user.repository.dataobject;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserCredentialsDO {
    private String userId;
    @ToString.Exclude private String passwordHash;
}
