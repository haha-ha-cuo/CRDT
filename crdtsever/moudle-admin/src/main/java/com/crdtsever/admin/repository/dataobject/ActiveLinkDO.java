package com.crdtsever.admin.repository.dataobject;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ActiveLinkDO {
    private String linkId;
    private Long expiresAt;
}
