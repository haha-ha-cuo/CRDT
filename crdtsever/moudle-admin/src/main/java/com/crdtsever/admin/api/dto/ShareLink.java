package com.crdtsever.admin.api.dto;

import java.time.Instant;

public record ShareLink(String linkId, String token, String role, Instant expiresAt) {}
