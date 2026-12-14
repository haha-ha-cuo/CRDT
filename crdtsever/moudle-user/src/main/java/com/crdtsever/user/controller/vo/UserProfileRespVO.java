package com.crdtsever.user.controller.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserProfileRespVO {
    private String userId;
    private String account;
    private String nickname;
    @ToString.Exclude private String email;
    @ToString.Exclude private String phone;
}
