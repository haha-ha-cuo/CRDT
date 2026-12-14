package com.crdtsever.history.repository.dataobject;

import java.time.Instant;

public record DocumentVersionDO(String versionId, long snapshotId, String name, String userId, Instant createdAt,
                                long throughSeq) {}
