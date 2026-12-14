package com.crdtsever.history.controller.vo;

import java.time.Instant;

public record VersionRespVO(String versionId, String name, String userId, Instant createdAt, long throughSeq) {}
