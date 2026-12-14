package com.crdtsever.admin.repository.dataobject;

public record DocumentShareLinkDO(String linkId, String documentId, String creatorId, String tokenDigest,
                                  String role, Long expiresAt) {}
