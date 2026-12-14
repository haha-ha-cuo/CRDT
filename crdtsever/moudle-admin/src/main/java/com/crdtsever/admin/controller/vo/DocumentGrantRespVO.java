package com.crdtsever.admin.controller.vo;

import java.time.Instant;

public record DocumentGrantRespVO(String documentToken, String role, Instant expiresAt) {}
