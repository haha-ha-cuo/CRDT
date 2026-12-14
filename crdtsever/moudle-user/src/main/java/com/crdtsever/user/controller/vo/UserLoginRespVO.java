package com.crdtsever.user.controller.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserLoginRespVO {
    @ToString.Exclude private String accessToken;
    private UserProfileRespVO user;
}
