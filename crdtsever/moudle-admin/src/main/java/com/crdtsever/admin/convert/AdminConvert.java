package com.crdtsever.admin.convert;

import com.crdtsever.admin.api.dto.AccessDecision;
import com.crdtsever.admin.api.dto.DocumentGrant;
import com.crdtsever.admin.api.dto.Member;
import com.crdtsever.admin.api.dto.MemberPage;
import com.crdtsever.admin.api.dto.ShareLink;
import com.crdtsever.admin.controller.vo.AccessDecisionRespVO;
import com.crdtsever.admin.controller.vo.DocumentGrantRespVO;
import com.crdtsever.admin.controller.vo.MemberPageRespVO;
import com.crdtsever.admin.controller.vo.MemberRespVO;
import com.crdtsever.admin.controller.vo.ShareLinkRespVO;
import com.crdtsever.admin.repository.dataobject.MemberProfileDO;

public final class AdminConvert {
    private AdminConvert() {}

    public static Member toMember(MemberProfileDO row) {
        var member = row.member();
        return new Member(member.userId(), row.account(), row.nickname(), member.role(), member.joinedAt());
    }

    public static MemberRespVO toResponse(Member member) {
        return new MemberRespVO(member.userId(), member.account(), member.nickname(), member.role(), member.joinedAt());
    }

    public static MemberPageRespVO toResponse(MemberPage page) {
        var items = page.items().stream().map(AdminConvert::toResponse).toList();
        return new MemberPageRespVO(items, page.total(), page.page(), page.pageSize());
    }

    public static ShareLinkRespVO toResponse(ShareLink link) {
        return new ShareLinkRespVO(link.linkId(), link.token(), link.role(), link.expiresAt());
    }

    public static DocumentGrantRespVO toResponse(DocumentGrant grant) {
        return new DocumentGrantRespVO(grant.documentToken(), grant.role(), grant.expiresAt());
    }

    public static AccessDecisionRespVO toResponse(AccessDecision decision) {
        return new AccessDecisionRespVO(decision.userId(), decision.role());
    }
}
