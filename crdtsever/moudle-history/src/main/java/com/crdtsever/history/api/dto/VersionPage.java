package com.crdtsever.history.api.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class VersionPage {
    private List<VersionInfo> items;
    private long total;
    private int page;
    private int pageSize;
}
