package com.crdtsever.user.repository.dataobject;

public record UserSessionDO(String userId, String tokenDigest, long expiresAt) {}
