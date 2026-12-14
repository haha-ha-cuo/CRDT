package com.crdtsever.history.controller.vo;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateBatchRespVO {
    private List<UpdateRespVO> items;
    private long latestSeq;
    private long generation;
}
