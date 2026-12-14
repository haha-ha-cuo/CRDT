package com.crdtsever.history.controller.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SnapshotReqVO {
    private Long throughSeq;
    private Integer encodingVersion;
    @ToString.Exclude private String snapshot;
    private Long generation;
}
