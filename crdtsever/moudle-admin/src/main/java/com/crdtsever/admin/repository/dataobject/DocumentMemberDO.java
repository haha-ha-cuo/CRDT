package com.crdtsever.admin.repository.dataobject;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DocumentMemberDO {
    private String documentId;
    private String userId;
    private String role;
    private Instant joinedAt;
}
