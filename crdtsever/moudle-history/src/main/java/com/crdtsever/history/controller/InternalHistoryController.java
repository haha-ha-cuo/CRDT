package com.crdtsever.history.controller;

import com.crdtsever.admin.api.AdminApi;
import com.crdtsever.history.api.dto.HistoryAccess;
import com.crdtsever.history.controller.vo.SnapshotHeadRespVO;
import com.crdtsever.history.controller.vo.SnapshotReqVO;
import com.crdtsever.history.controller.vo.UpdateAckRespVO;
import com.crdtsever.history.controller.vo.UpdateBatchRespVO;
import com.crdtsever.history.controller.vo.UpdateReqVO;
import com.crdtsever.history.convert.HistoryConvert;
import com.crdtsever.history.service.HistoryService;
import com.crdtsever.user.api.UserIdentity;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/history/internal/{documentId}")
public class InternalHistoryController {
    private final AdminApi admin;
    private final UserIdentity identity;
    private final HistoryService history;

    public InternalHistoryController(
            AdminApi admin, UserIdentity identity, HistoryService history) {
        this.admin = admin;
        this.identity = identity;
        this.history = history;
    }

    @GetMapping("/snapshots/latest")
    SnapshotHeadRespVO latest(@PathVariable String documentId, @RequestHeader HttpHeaders headers) {
        return HistoryConvert.toResponse(history.latest(access(documentId, headers)));
    }

    @PostMapping("/snapshots")
    SnapshotHeadRespVO snapshot(
            @PathVariable String documentId,
            @RequestHeader HttpHeaders headers,
            @RequestBody SnapshotReqVO body) {
        return HistoryConvert.toResponse(
                history.snapshot(
                        access(documentId, headers),
                        body.getThroughSeq(),
                        body.getEncodingVersion(),
                        HistoryConvert.decode(body.getSnapshot()),
                        body.getGeneration() == null ? 0 : body.getGeneration()));
    }

    @GetMapping("/updates")
    UpdateBatchRespVO updates(
            @PathVariable String documentId,
            @RequestHeader HttpHeaders headers,
            @RequestParam(defaultValue = "0") long afterSeq) {
        return HistoryConvert.toResponse(history.updates(access(documentId, headers), afterSeq));
    }

    @PostMapping("/updates")
    UpdateAckRespVO append(
            @PathVariable String documentId,
            @RequestHeader HttpHeaders headers,
            @RequestBody UpdateReqVO body) {
        long seq =
                history.append(
                        access(documentId, headers),
                        body.getUpdateId(),
                        body.getUserId(),
                        HistoryConvert.decode(body.getUpdate()),
                        body.getGeneration() == null ? 0 : body.getGeneration());
        return new UpdateAckRespVO(seq);
    }

    private HistoryAccess access(String id, HttpHeaders headers) {
        admin.requireService(headers.getFirst("X-Service-Token"));
        String token = headers.getFirst("X-Document-Token");
        String userId =
                identity.requireDocumentActor(headers.getFirst(HttpHeaders.AUTHORIZATION), token);
        return new HistoryAccess(id, userId, token);
    }
}
