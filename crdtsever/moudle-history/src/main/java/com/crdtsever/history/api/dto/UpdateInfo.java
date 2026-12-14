package com.crdtsever.history.api.dto;

public record UpdateInfo(long seq, String updateId, String userId, byte[] update) {}
