package com.crdtsever.history.api.dto;

public record SnapshotHead(long generation, SnapshotInfo snapshot) {}
