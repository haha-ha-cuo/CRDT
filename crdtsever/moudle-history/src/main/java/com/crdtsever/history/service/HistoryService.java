package com.crdtsever.history.service;

import com.crdtsever.history.api.HistoryApi;
import com.crdtsever.history.api.dto.HistoryAccess;
import com.crdtsever.history.api.dto.RestoreResult;
import com.crdtsever.history.api.dto.SnapshotHead;
import com.crdtsever.history.api.dto.VersionInfo;

public interface HistoryService extends HistoryApi {
    VersionInfo save(HistoryAccess access, String name);

    RestoreResult restore(HistoryAccess access, String versionId);

    long append(
            HistoryAccess access, String updateId, String userId, byte[] update, long generation);

    SnapshotHead snapshot(
            HistoryAccess access,
            Long throughSeq,
            Integer encodingVersion,
            byte[] snapshot,
            long generation);
}
