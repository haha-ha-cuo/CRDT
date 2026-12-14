package com.crdtsever.history.api.dto;

import java.util.List;

public record VersionDetail(VersionInfo version, SnapshotInfo snapshot, List<UpdateInfo> updates) {}
