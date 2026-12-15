package com.crdtsever.history.controller;

import com.crdtsever.history.api.dto.HistoryAccess;
import com.crdtsever.history.controller.vo.RestoreRespVO;
import com.crdtsever.history.controller.vo.VersionCreateReqVO;
import com.crdtsever.history.controller.vo.VersionDetailRespVO;
import com.crdtsever.history.controller.vo.VersionPageRespVO;
import com.crdtsever.history.controller.vo.VersionRespVO;
import com.crdtsever.history.convert.HistoryConvert;
import com.crdtsever.history.service.HistoryService;
import com.crdtsever.user.api.UserIdentity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/history/{documentId}/versions")
public class HistoryController {
    private final UserIdentity identity;
    private final HistoryService history;

    public HistoryController(UserIdentity identity, HistoryService history) {
        this.identity = identity;
        this.history = history;
    }

    @GetMapping
    VersionPageRespVO versions(
            @PathVariable String documentId,
            @RequestHeader HttpHeaders headers,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        return HistoryConvert.toResponse(
                history.versions(access(documentId, headers), page, pageSize));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    VersionRespVO save(
            @PathVariable String documentId,
            @RequestHeader HttpHeaders headers,
            @RequestParam(required = false) Long generation,
            @RequestBody VersionCreateReqVO body) {
        return HistoryConvert.toResponse(
                history.save(access(documentId, headers), body.getName(), generation));
    }

    @GetMapping("/{versionId}")
    VersionDetailRespVO version(
            @PathVariable String documentId,
            @PathVariable String versionId,
            @RequestHeader HttpHeaders headers) {
        return HistoryConvert.toResponse(history.version(access(documentId, headers), versionId));
    }

    @PostMapping("/{versionId}/restore")
    RestoreRespVO restore(
            @RequestParam(required = false) Long generation,
            @PathVariable String documentId,
            @PathVariable String versionId,
            @RequestHeader HttpHeaders headers) {
        return HistoryConvert.toResponse(
                history.restore(access(documentId, headers), versionId, generation));
    }

    private HistoryAccess access(String id, HttpHeaders headers) {
        String userId = identity.requireUserId(headers.getFirst(HttpHeaders.AUTHORIZATION));
        return new HistoryAccess(id, userId, headers.getFirst("X-Document-Token"));
    }
}
