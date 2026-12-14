package com.crdtsever.history.controller.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RestoreRespVO {
    private String backupVersionId;
    private long generation;
    private long latestSeq;
}
