package com.crdtsever.file.controller;

import com.crdtsever.file.controller.vo.DocumentCreateReqVO;
import com.crdtsever.file.controller.vo.DocumentPageRespVO;
import com.crdtsever.file.controller.vo.DocumentRenameReqVO;
import com.crdtsever.file.controller.vo.DocumentRespVO;
import com.crdtsever.file.convert.DocumentConvert;
import com.crdtsever.file.service.DocumentService;
import com.crdtsever.user.api.UserIdentity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/file")
public class DocumentController {
    private final UserIdentity identity;
    private final DocumentService documents;

    public DocumentController(UserIdentity identity, DocumentService documents) {
        this.identity = identity;
        this.documents = documents;
    }

    @GetMapping
    DocumentPageRespVO list(
            @RequestHeader(value = "Authorization", required = false) String auth,
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "all") String scope,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        return DocumentConvert.toResponse(
                documents.list(identity.requireUserId(auth), keyword, scope, page, pageSize));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    DocumentRespVO create(
            @RequestHeader(value = "Authorization", required = false) String auth,
            @RequestBody DocumentCreateReqVO body) {
        return DocumentConvert.toResponse(
                documents.create(identity.requireUserId(auth), body.getTitle(), body.getType()));
    }

    @GetMapping("/{id}")
    DocumentRespVO detail(
            @PathVariable String id,
            @RequestHeader(value = "Authorization", required = false) String auth,
            @RequestHeader(value = "X-Document-Token", required = false) String documentToken) {
        return DocumentConvert.toResponse(
                documents.requireActive(
                        id, identity.requireDocumentActor(auth, documentToken), documentToken));
    }

    @PatchMapping("/{id}")
    DocumentRespVO rename(
            @PathVariable String id,
            @RequestHeader(value = "Authorization", required = false) String auth,
            @RequestBody DocumentRenameReqVO body) {
        return DocumentConvert.toResponse(
                documents.rename(id, identity.requireUserId(auth), body.getTitle()));
    }

    @DeleteMapping("/{id}")
    void trash(
            @PathVariable String id,
            @RequestHeader(value = "Authorization", required = false) String auth) {
        documents.trash(id, identity.requireUserId(auth));
    }

    @PostMapping("/{id}/restore")
    DocumentRespVO restore(
            @PathVariable String id,
            @RequestHeader(value = "Authorization", required = false) String auth) {
        return DocumentConvert.toResponse(documents.restore(id, identity.requireUserId(auth)));
    }

    @DeleteMapping("/{id}/permanent")
    void delete(
            @PathVariable String id,
            @RequestHeader(value = "Authorization", required = false) String auth) {
        documents.delete(id, identity.requireUserId(auth));
    }
}
