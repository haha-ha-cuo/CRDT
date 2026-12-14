package com.crdtsever.user.controller.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserPasswordUpdateReqVO {
    @ToString.Exclude private String currentPassword;
    @ToString.Exclude private String newPassword;
}
