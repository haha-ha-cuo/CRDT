package com.crdtsever.history.controller.vo;

public record RestoreRespVO(String backupVersionId, long generation, long latestSeq) {}
