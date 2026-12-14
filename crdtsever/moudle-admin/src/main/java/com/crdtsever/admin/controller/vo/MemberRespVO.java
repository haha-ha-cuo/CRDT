package com.crdtsever.admin.controller.vo;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MemberRespVO {
    private String userId;
    private String account;
    private String nickname;
    private String role;
    private Instant joinedAt;
}
