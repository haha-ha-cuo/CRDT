package com.crdtsever.user.api.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserLogin {
    @ToString.Exclude private String accessToken;
    private UserProfile user;
}
