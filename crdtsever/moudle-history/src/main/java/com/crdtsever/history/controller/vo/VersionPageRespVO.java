package com.crdtsever.history.controller.vo;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class VersionPageRespVO {
    private List<VersionRespVO> items;
    private long total;
    private int page;
    private int pageSize;
}
