package com.crdtsever.history.api.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateBatch {
    private List<UpdateInfo> items;
    private long latestSeq;
    private long generation;
}
