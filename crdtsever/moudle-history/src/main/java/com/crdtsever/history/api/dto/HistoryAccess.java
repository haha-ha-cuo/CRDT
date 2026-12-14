package com.crdtsever.history.api.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class HistoryAccess {
    private String documentId;
    private String userId;
    @ToString.Exclude private String documentToken;
}
