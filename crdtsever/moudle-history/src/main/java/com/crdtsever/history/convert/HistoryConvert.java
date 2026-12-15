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
import java.util.Base64;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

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
        return new VersionInfo(
                row.getVersionId(),
                row.getName(),
                row.getUserId(),
                row.getCreatorNickname(),
                row.getCreatedAt(),
                row.getThroughSeq());
    }

    public static SnapshotInfo snapshot(DocumentSnapshotDO row) {
        return new SnapshotInfo(row.getThroughSeq(), row.getEncodingVersion(), row.getSnapshot());
    }

    public static List<UpdateInfo> updates(List<DocumentUpdateDO> rows) {
        return rows.stream()
                .map(
                        row ->
                                new UpdateInfo(
                                        row.getSeq(),
                                        row.getUpdateId(),
                                        row.getUserId(),
                                        row.getUpdate()))
                .toList();
    }

    public static VersionRespVO toResponse(VersionInfo version) {
        return new VersionRespVO(
                version.getVersionId(),
                version.getName(),
                version.getUserId(),
                version.getCreatorNickname(),
                version.getCreatedAt(),
                version.getThroughSeq());
    }

    public static VersionPageRespVO toResponse(VersionPage page) {
        var items = page.getItems().stream().map(HistoryConvert::toResponse).toList();
        return new VersionPageRespVO(items, page.getTotal(), page.getPage(), page.getPageSize());
    }

    public static VersionDetailRespVO toResponse(VersionDetail detail) {
        return new VersionDetailRespVO(
                toResponse(detail.getVersion()),
                toResponse(detail.getSnapshot()),
                updateResponses(detail.getUpdates()));
    }

    public static RestoreRespVO toResponse(RestoreResult result) {
        return new RestoreRespVO(
                result.getBackupVersionId(), result.getGeneration(), result.getLatestSeq());
    }

    public static SnapshotHeadRespVO toResponse(SnapshotHead head) {
        var snapshot = toResponse(head.getSnapshot());
        return new SnapshotHeadRespVO(
                snapshot.getThroughSeq(),
                snapshot.getEncodingVersion(),
                snapshot.getSnapshot(),
                head.getGeneration());
    }

    public static UpdateBatchRespVO toResponse(UpdateBatch batch) {
        return new UpdateBatchRespVO(
                updateResponses(batch.getItems()), batch.getLatestSeq(), batch.getGeneration());
    }

    private static SnapshotRespVO toResponse(SnapshotInfo snapshot) {
        String data =
                snapshot.getSnapshot() == null
                        ? null
                        : Base64.getEncoder().encodeToString(snapshot.getSnapshot());
        return new SnapshotRespVO(snapshot.getThroughSeq(), snapshot.getEncodingVersion(), data);
    }

    private static List<UpdateRespVO> updateResponses(List<UpdateInfo> items) {
        return items.stream()
                .map(
                        item ->
                                new UpdateRespVO(
                                        item.getSeq(),
                                        item.getUpdateId(),
                                        item.getUserId(),
                                        Base64.getEncoder().encodeToString(item.getUpdate())))
                .toList();
    }
}
