package com.crdtsever.history.convert;

import com.crdtsever.history.api.dto.RestoreResult;
import com.crdtsever.history.api.dto.SnapshotHead;
import com.crdtsever.history.api.dto.SnapshotInfo;
import com.crdtsever.history.api.dto.UpdateBatch;
import com.crdtsever.history.api.dto.UpdateInfo;
import com.crdtsever.history.api.dto.VersionDetail;
import com.crdtsever.history.api.dto.VersionInfo;
import com.crdtsever.history.api.dto.VersionPage;
import com.crdtsever.history.controller.vo.RestoreRespVO;
import com.crdtsever.history.controller.vo.SnapshotHeadRespVO;
import com.crdtsever.history.controller.vo.SnapshotRespVO;
import com.crdtsever.history.controller.vo.UpdateBatchRespVO;
import com.crdtsever.history.controller.vo.UpdateRespVO;
import com.crdtsever.history.controller.vo.VersionDetailRespVO;
import com.crdtsever.history.controller.vo.VersionPageRespVO;
import com.crdtsever.history.controller.vo.VersionRespVO;
import com.crdtsever.history.repository.dataobject.DocumentSnapshotDO;
import com.crdtsever.history.repository.dataobject.DocumentUpdateDO;
import com.crdtsever.history.repository.dataobject.DocumentVersionDO;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Base64;
import java.util.List;

public final class HistoryConvert {
    private HistoryConvert() {}

    public static byte[] decode(String value) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "缺少二进制数据");
        }
        try {
            return Base64.getDecoder().decode(value);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Base64 数据无效");
        }
    }

    public static VersionInfo version(DocumentVersionDO row) {
        return new VersionInfo(row.versionId(), row.name(), row.userId(), row.createdAt(), row.throughSeq());
    }

    public static SnapshotInfo snapshot(DocumentSnapshotDO row) {
        return new SnapshotInfo(row.throughSeq(), row.encodingVersion(), row.snapshot());
    }

    public static List<UpdateInfo> updates(List<DocumentUpdateDO> rows) {
        return rows.stream().map(row -> new UpdateInfo(row.seq(), row.updateId(), row.userId(), row.update())).toList();
    }

    public static VersionRespVO toResponse(VersionInfo version) {
        return new VersionRespVO(version.versionId(), version.name(), version.userId(),
                version.createdAt(), version.throughSeq());
    }

    public static VersionPageRespVO toResponse(VersionPage page) {
        var items = page.items().stream().map(HistoryConvert::toResponse).toList();
        return new VersionPageRespVO(items, page.total(), page.page(), page.pageSize());
    }

    public static VersionDetailRespVO toResponse(VersionDetail detail) {
        return new VersionDetailRespVO(toResponse(detail.version()), toResponse(detail.snapshot()),
                updateResponses(detail.updates()));
    }

    public static RestoreRespVO toResponse(RestoreResult result) {
        return new RestoreRespVO(result.backupVersionId(), result.generation(), result.latestSeq());
    }

    public static SnapshotHeadRespVO toResponse(SnapshotHead head) {
        var snapshot = toResponse(head.snapshot());
        return new SnapshotHeadRespVO(snapshot.throughSeq(), snapshot.encodingVersion(), snapshot.snapshot(),
                head.generation());
    }

    public static UpdateBatchRespVO toResponse(UpdateBatch batch) {
        return new UpdateBatchRespVO(updateResponses(batch.items()), batch.latestSeq(), batch.generation());
    }

    private static SnapshotRespVO toResponse(SnapshotInfo snapshot) {
        String data = snapshot.snapshot() == null ? null : Base64.getEncoder().encodeToString(snapshot.snapshot());
        return new SnapshotRespVO(snapshot.throughSeq(), snapshot.encodingVersion(), data);
    }

    private static List<UpdateRespVO> updateResponses(List<UpdateInfo> items) {
        return items.stream().map(item -> new UpdateRespVO(item.seq(), item.updateId(), item.userId(),
                Base64.getEncoder().encodeToString(item.update()))).toList();
    }
}
