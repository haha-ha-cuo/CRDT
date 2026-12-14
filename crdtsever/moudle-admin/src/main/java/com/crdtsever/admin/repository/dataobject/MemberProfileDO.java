package com.crdtsever.admin.repository.dataobject;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MemberProfileDO {
    private DocumentMemberDO member;
    private String account;
    private String nickname;
}
