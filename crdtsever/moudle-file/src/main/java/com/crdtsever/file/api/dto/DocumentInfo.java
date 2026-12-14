package com.crdtsever.file.api.dto;

import java.time.Instant;

public record DocumentInfo(String documentId, String title, String type, String ownerId,
                           String role, Instant createdAt, Instant updatedAt, Instant deletedAt) {}
