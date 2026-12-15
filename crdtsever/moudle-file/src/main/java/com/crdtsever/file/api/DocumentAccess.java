package com.crdtsever.file.api;

import com.crdtsever.file.api.dto.DocumentInfo;

public interface DocumentAccess {
    DocumentInfo requireActive(String documentId, String userId);

    DocumentInfo requireActive(String documentId, String userId, String documentToken);

    DocumentInfo lockActive(String documentId, String userId, String documentToken);

    void lockOwnedDocument(String documentId, String userId);

    void markContentChanged(String documentId);
}
