package com.crdtsever.file.repository.dataobject;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DocumentAccessDO {
    private DocumentDO document;
    private String ownerNickname;
    private String role;
}
