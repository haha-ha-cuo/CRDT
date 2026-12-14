package com.crdtsever.file.repository.dataobject;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DocumentRows {
    private List<DocumentAccessDO> items;
    private long total;
}
