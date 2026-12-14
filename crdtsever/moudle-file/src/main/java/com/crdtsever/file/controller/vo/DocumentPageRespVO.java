package com.crdtsever.file.controller.vo;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DocumentPageRespVO {
    private List<DocumentRespVO> items;
    private long total;
    private int page;
    private int pageSize;
}
