package com.crdtsever.history.api;

import com.crdtsever.history.api.dto.HistoryAccess;
import com.crdtsever.history.api.dto.SnapshotHead;
import com.crdtsever.history.api.dto.UpdateBatch;
import com.crdtsever.history.api.dto.VersionDetail;
import com.crdtsever.history.api.dto.VersionPage;

public interface HistoryApi {
    VersionPage versions(HistoryAccess access, int page, int pageSize);

    VersionDetail version(HistoryAccess access, String versionId);

    SnapshotHead latest(HistoryAccess access);

    UpdateBatch updates(HistoryAccess access, long afterSeq);
}
