package com.crdtsever.user.controller.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserRegisterReqVO {
    private String account;
    @ToString.Exclude private String password;
    private String nickname;
}
