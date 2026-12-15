package com.crdtsever.history.repository.dataobject;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DocumentVersionDO {
    private String versionId;
    private long snapshotId;
    private String name;
    private String userId;
    private String creatorNickname;
    private Instant createdAt;
    private long throughSeq;
}
