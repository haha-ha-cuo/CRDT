package com.crdtsever.file.api;

import com.crdtsever.file.api.dto.DocumentInfo;
import com.crdtsever.file.api.dto.DocumentPage;

public interface DocumentApi extends DocumentAccess {
    DocumentPage list(String userId, String keyword, String scope, int page, int size);

    DocumentInfo create(String userId, String title, String type);

    DocumentInfo rename(String id, String userId, String title);

    void trash(String id, String userId);

    DocumentInfo restore(String id, String userId);

    void delete(String id, String userId);
}
