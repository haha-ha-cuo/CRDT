package com.crdtsever.admin.api.dto;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Member {
    private String userId;
    private String account;
    private String nickname;
    private String role;
    private Instant joinedAt;
}
