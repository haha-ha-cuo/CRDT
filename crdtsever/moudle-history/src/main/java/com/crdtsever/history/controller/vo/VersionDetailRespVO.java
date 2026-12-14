package com.crdtsever.history.controller.vo;

import java.util.List;

public record VersionDetailRespVO(VersionRespVO version, SnapshotRespVO snapshot, List<UpdateRespVO> updates) {}
