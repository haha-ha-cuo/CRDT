package com.crdtsever.file.api;

public interface ShareAccess {
    String requireRole(String documentId, String userId, String documentToken);
}
