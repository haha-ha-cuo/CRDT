package com.crdtsever.history.controller.vo;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class VersionRespVO {
    private String versionId;
    private String name;
    private String userId;
    private String creatorNickname;
    private Instant createdAt;
    private long throughSeq;
}
