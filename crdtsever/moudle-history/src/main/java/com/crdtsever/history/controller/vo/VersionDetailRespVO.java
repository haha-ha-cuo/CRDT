package com.crdtsever.history.controller.vo;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class VersionDetailRespVO {
    private VersionRespVO version;
    private SnapshotRespVO snapshot;
    private List<UpdateRespVO> updates;
}
