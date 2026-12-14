package com.crdtsever.history.repository.dataobject;

public record DocumentSnapshotDO(long snapshotId, long throughSeq, int encodingVersion, byte[] snapshot) {}
