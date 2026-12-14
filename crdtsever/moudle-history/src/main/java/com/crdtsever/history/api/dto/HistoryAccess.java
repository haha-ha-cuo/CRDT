package com.crdtsever.history.api.dto;

public record HistoryAccess(String documentId, String userId, String documentToken) {
    @Override
    public String toString() {
        return "HistoryAccess[documentId=" + documentId + ", userId=" + userId + "]";
    }
}
