package com.crdtsever.admin.repository.dataobject;

import java.time.Instant;

public record DocumentMemberDO(String documentId, String userId, String role, Instant joinedAt) {}
