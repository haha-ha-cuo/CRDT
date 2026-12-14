package com.crdtsever.file.repository.dataobject;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DocumentDO {
    private String documentId;
    private String title;
    private String type;
    private String ownerId;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant deletedAt;
}
