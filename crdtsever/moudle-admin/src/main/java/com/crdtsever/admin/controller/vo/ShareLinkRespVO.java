package com.crdtsever.admin.controller.vo;

import java.time.Instant;

public record ShareLinkRespVO(String linkId, String token, String role, Instant expiresAt) {}
