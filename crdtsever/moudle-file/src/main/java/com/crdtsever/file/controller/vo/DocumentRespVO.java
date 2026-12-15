package com.crdtsever.file.controller.vo;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DocumentRespVO {
    private String documentId;
    private String title;
    private String type;
    private String ownerId;
    private String ownerNickname;
    private String role;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant deletedAt;
}
