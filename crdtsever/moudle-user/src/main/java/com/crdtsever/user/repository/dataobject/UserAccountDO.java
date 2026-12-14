package com.crdtsever.user.repository.dataobject;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserAccountDO {
    private String userId;
    private String account;
    private String nickname;
    @ToString.Exclude private String email;
    @ToString.Exclude private String phone;
}
