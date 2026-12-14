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
        return new DocumentInfo(
                doc.getDocumentId(),
                doc.getTitle(),
                doc.getType(),
                doc.getOwnerId(),
                role,
                doc.getCreatedAt(),
                doc.getUpdatedAt(),
                doc.getDeletedAt());
    }

    public static DocumentPage toPage(DocumentRows rows, int page, int size) {
        var items =
                rows.getItems().stream()
                        .map(row -> toInfo(row.getDocument(), row.getRole()))
                        .toList();
        return new DocumentPage(items, rows.getTotal(), page, size);
    }

    public static DocumentRespVO toResponse(DocumentInfo doc) {
        return new DocumentRespVO(
                doc.getDocumentId(),
                doc.getTitle(),
                doc.getType(),
                doc.getOwnerId(),
                doc.getRole(),
                doc.getCreatedAt(),
                doc.getUpdatedAt(),
                doc.getDeletedAt());
    }

    public static DocumentPageRespVO toResponse(DocumentPage page) {
        var items = page.getItems().stream().map(DocumentConvert::toResponse).toList();
        return new DocumentPageRespVO(items, page.getTotal(), page.getPage(), page.getPageSize());
    }
}
