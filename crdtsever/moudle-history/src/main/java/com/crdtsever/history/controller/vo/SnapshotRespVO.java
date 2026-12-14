package com.crdtsever.history.controller.vo;

public record SnapshotRespVO(long throughSeq, int encodingVersion, String snapshot) {}
