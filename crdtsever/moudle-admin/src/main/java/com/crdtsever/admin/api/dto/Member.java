package com.crdtsever.admin.api.dto;

import java.time.Instant;

public record Member(String userId, String account, String nickname, String role, Instant joinedAt) {}
