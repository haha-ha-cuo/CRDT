package com.crdtsever.history.api.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class VersionDetail {
    private VersionInfo version;
    private SnapshotInfo snapshot;
    private List<UpdateInfo> updates;
}
