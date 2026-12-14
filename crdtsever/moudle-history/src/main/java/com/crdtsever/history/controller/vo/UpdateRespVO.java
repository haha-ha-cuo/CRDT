package com.crdtsever.history.controller.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateRespVO {
    private long seq;
    private String updateId;
    private String userId;
    @ToString.Exclude private String update;
}
