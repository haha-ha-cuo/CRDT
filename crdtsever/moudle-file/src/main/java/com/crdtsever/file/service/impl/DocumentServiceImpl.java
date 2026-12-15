package com.crdtsever.file.service.impl;

import static org.springframework.http.HttpStatus.*;

import com.crdtsever.file.api.ShareAccess;
import com.crdtsever.file.api.dto.DocumentInfo;
import com.crdtsever.file.api.dto.DocumentPage;
import com.crdtsever.file.convert.DocumentConvert;
import com.crdtsever.file.repository.DocumentRepository;
import com.crdtsever.file.repository.dataobject.DocumentAccessDO;
import com.crdtsever.file.repository.dataobject.DocumentDO;
import com.crdtsever.file.service.DocumentService;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DocumentServiceImpl implements DocumentService {
    private static final Set<String> SCOPES = Set.of("all", "mine", "shared", "trash");
    private final DocumentRepository documents;
    private final ShareAccess shares;

    public DocumentServiceImpl(DocumentRepository documents, ShareAccess shares) {
        this.documents = documents;
        this.shares = shares;
    }

    @Override
    @Transactional(readOnly = true)
    public DocumentPage list(String userId, String keyword, String scope, int page, int size) {
        if (!SCOPES.contains(scope) || page < 1 || size < 1 || size > 100) {
            throw new ResponseStatusException(BAD_REQUEST, "文档范围或分页参数不合法");
        }
        var rows = documents.list(userId, keyword.strip(), scope, page, size);
        return DocumentConvert.toPage(rows, page, size);
    }

    @Override
    @Transactional
    public DocumentInfo create(String userId, String title, String type) {
        if (!"spreadsheet".equals(type)) {
            throw new ResponseStatusException(BAD_REQUEST, "仅支持电子表格");
        }
        String id = UUID.randomUUID().toString();
        documents.create(id, titleOf(title), type, userId);
        return requireActive(id, userId);
    }

    @Override
    public DocumentInfo requireActive(String documentId, String userId) {
        return requireActive(documentId, userId, null);
    }

    @Override
    public DocumentInfo requireActive(String documentId, String userId, String documentToken) {
        return active(documentId, userId, documentToken, false);
    }

    @Override
    public DocumentInfo lockActive(String documentId, String userId, String documentToken) {
        return active(documentId, userId, documentToken, true);
    }

    private DocumentInfo active(
            String documentId, String userId, String documentToken, boolean lock) {
        DocumentAccessDO row =
                documents
                        .find(documentId, userId, lock)
                        .filter(item -> item.getDocument().getDeletedAt() == null)
                        .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "文档不存在"));
        String role =
                row.getRole() != null
                        ? row.getRole()
                        : shares.requireRole(documentId, userId, documentToken);
        return DocumentConvert.toInfo(row, role);
    }

    @Override
    public void lockOwnedDocument(String documentId, String userId) {
        requireOwner(documentId, userId, false);
    }

    @Override
    public void markContentChanged(String documentId) {
        documents.markContentChanged(documentId);
    }

    @Override
    @Transactional
    public DocumentInfo rename(String id, String userId, String title) {
        requireOwner(id, userId, false);
        documents.rename(id, titleOf(title));
        return requireActive(id, userId);
    }

    @Override
    @Transactional
    public void trash(String id, String userId) {
        requireOwner(id, userId, false);
        documents.trash(id);
    }

    @Override
    @Transactional
    public DocumentInfo restore(String id, String userId) {
        requireOwner(id, userId, true);
        documents.restore(id);
        return requireActive(id, userId);
    }

    @Override
    @Transactional
    public void delete(String id, String userId) {
        requireOwner(id, userId, true);
        documents.delete(id);
    }

    private void requireOwner(String id, String userId, boolean inTrash) {
        DocumentDO doc =
                documents
                        .find(id, userId, true)
                        .map(DocumentAccessDO::getDocument)
                        .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "文档不存在"));
        if (!doc.getOwnerId().equals(userId)) {
            throw new ResponseStatusException(FORBIDDEN, "仅文档所有者可操作");
        }
        if ((doc.getDeletedAt() != null) != inTrash) {
            throw new ResponseStatusException(CONFLICT, inTrash ? "文档不在回收站" : "文档已在回收站");
        }
    }

    private static String titleOf(String title) {
        String value = title == null ? "" : title.strip();
        if (value.isEmpty() || value.codePointCount(0, value.length()) > 120) {
            throw new ResponseStatusException(BAD_REQUEST, "文档标题须为 1–120 个字符");
        }
        return value;
    }
}
