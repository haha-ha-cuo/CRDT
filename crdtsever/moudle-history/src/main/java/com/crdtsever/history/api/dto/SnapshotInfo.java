package com.crdtsever.history.api.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SnapshotInfo {
    private long throughSeq;
    private int encodingVersion;
    @ToString.Exclude private byte[] snapshot;
}
