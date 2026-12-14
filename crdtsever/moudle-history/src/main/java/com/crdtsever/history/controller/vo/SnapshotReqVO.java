package com.crdtsever.history.controller.vo;

public record SnapshotReqVO(Long throughSeq, Integer encodingVersion, String snapshot, Long generation) {}
