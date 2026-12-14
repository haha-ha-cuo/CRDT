package com.crdtsever.history.repository.dataobject;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DocumentUpdateDO {
    private long seq;
    private String updateId;
    private String userId;
    @ToString.Exclude private byte[] update;
}
