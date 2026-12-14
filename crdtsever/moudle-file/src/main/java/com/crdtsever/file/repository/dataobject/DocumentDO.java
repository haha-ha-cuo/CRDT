package com.crdtsever.file.repository.dataobject;

import java.time.Instant;

public record DocumentDO(String documentId, String title, String type, String ownerId, Instant createdAt,
                         Instant updatedAt, Instant deletedAt) {}
