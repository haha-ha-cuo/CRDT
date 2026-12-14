package com.crdtsever.admin.controller.vo;

import java.time.Instant;

public record ShareLinkCreateReqVO(String role, Instant expiresAt) {}
