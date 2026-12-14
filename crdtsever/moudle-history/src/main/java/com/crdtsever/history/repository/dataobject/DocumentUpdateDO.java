package com.crdtsever.history.repository.dataobject;

public record DocumentUpdateDO(long seq, String updateId, String userId, byte[] update) {}
