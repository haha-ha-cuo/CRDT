package com.crdtsever.admin.controller.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ShareLinkRedeemReqVO {
    @ToString.Exclude private String token;
}
