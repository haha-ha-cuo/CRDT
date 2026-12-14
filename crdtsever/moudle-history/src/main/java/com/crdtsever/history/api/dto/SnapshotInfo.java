package com.crdtsever.history.api.dto;

public record SnapshotInfo(long throughSeq, int encodingVersion, byte[] snapshot) {}
