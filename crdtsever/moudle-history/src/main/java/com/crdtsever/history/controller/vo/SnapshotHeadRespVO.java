package com.crdtsever.history.controller.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SnapshotHeadRespVO {
    private long throughSeq;
    private int encodingVersion;
    @ToString.Exclude private String snapshot;
    private long generation;
}
