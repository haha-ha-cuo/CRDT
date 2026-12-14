package com.crdtsever.admin.controller.vo;

import java.time.Instant;

public record MemberRespVO(String userId, String account, String nickname, String role, Instant joinedAt) {}
