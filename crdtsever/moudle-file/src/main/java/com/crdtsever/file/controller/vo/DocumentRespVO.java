package com.crdtsever.file.controller.vo;

import java.time.Instant;

public record DocumentRespVO(String documentId, String title, String type, String ownerId, String role,
                             Instant createdAt, Instant updatedAt, Instant deletedAt) {}
