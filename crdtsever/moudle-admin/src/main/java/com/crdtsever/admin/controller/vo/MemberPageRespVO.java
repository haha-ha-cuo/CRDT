package com.crdtsever.admin.controller.vo;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MemberPageRespVO {
    private List<MemberRespVO> items;
    private long total;
    private int page;
    private int pageSize;
}
