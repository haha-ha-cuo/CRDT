package com.crdtsever.history.api.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateInfo {
    private long seq;
    private String updateId;
    private String userId;
    @ToString.Exclude private byte[] update;
}
