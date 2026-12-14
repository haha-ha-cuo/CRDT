package com.crdtsever.history.api.dto;

public record RestoreResult(String backupVersionId, long generation, long latestSeq) {}
