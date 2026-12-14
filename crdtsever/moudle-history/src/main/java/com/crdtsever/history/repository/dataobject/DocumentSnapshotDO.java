package com.crdtsever.history.repository.dataobject;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DocumentSnapshotDO {
    private long snapshotId;
    private long throughSeq;
    private int encodingVersion;
    @ToString.Exclude private byte[] snapshot;
}
