package com.crdtsever.file.convert;

import com.crdtsever.file.api.dto.DocumentInfo;
import com.crdtsever.file.api.dto.DocumentPage;
import com.crdtsever.file.controller.vo.DocumentPageRespVO;
import com.crdtsever.file.controller.vo.DocumentRespVO;
import com.crdtsever.file.repository.dataobject.DocumentDO;
import com.crdtsever.file.repository.dataobject.DocumentRows;

public final class DocumentConvert {
    private DocumentConvert() {}

    public static DocumentInfo toInfo(DocumentDO doc, String role) {
        return new DocumentInfo(doc.documentId(), doc.title(), doc.type(), doc.ownerId(), role,
                doc.createdAt(), doc.updatedAt(), doc.deletedAt());
    }

    public static DocumentPage toPage(DocumentRows rows, int page, int size) {
        var items = rows.items().stream().map(row -> toInfo(row.document(), row.role())).toList();
        return new DocumentPage(items, rows.total(), page, size);
    }

    public static DocumentRespVO toResponse(DocumentInfo doc) {
        return new DocumentRespVO(doc.documentId(), doc.title(), doc.type(), doc.ownerId(), doc.role(),
                doc.createdAt(), doc.updatedAt(), doc.deletedAt());
    }

    public static DocumentPageRespVO toResponse(DocumentPage page) {
        var items = page.items().stream().map(DocumentConvert::toResponse).toList();
        return new DocumentPageRespVO(items, page.total(), page.page(), page.pageSize());
    }
}
