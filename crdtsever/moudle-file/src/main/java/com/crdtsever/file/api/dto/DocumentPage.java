package com.crdtsever.file.api.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DocumentPage {
    private List<DocumentInfo> items;
    private long total;
    private int page;
    private int pageSize;
}
