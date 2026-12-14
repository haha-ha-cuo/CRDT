package com.crdtsever.history.api.dto;

import java.time.Instant;

public record VersionInfo(String versionId, String name, String userId, Instant createdAt, long throughSeq) {}
