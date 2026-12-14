package com.crdtsever.admin.repository.dataobject;

public record DocumentGrantDO(String tokenDigest, String linkId, String userId, long expiresAt) {}
