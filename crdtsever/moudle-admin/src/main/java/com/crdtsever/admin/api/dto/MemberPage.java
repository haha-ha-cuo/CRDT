package com.crdtsever.admin.api.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MemberPage {
    private List<Member> items;
    private long total;
    private int page;
    private int pageSize;
}
