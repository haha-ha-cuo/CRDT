package com.crdtsever.admin.api.dto;

import java.time.Instant;

public record DocumentGrant(String documentToken, String role, Instant expiresAt) {}
