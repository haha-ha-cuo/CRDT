package com.crdtsever.history.controller.vo;

public record SnapshotHeadRespVO(long throughSeq, int encodingVersion, String snapshot, long generation) {}
