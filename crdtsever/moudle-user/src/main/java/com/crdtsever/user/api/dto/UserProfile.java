package com.crdtsever.user.api.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserProfile {
    private String userId;
    private String account;
    private String nickname;
    @ToString.Exclude private String email;
    @ToString.Exclude private String phone;
}
