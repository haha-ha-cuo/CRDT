package com.crdtsever.admin.convert;

import com.crdtsever.admin.api.dto.AccessDecision;
import com.crdtsever.admin.api.dto.DocumentGrant;
import com.crdtsever.admin.api.dto.Member;
import com.crdtsever.admin.api.dto.MemberPage;
import com.crdtsever.admin.api.dto.ShareLink;
import com.crdtsever.admin.api.dto.ShareLinkSummary;
import com.crdtsever.admin.controller.vo.AccessDecisionRespVO;
import com.crdtsever.admin.controller.vo.DocumentGrantRespVO;
import com.crdtsever.admin.controller.vo.MemberPageRespVO;
import com.crdtsever.admin.controller.vo.MemberRespVO;
import com.crdtsever.admin.controller.vo.ShareLinkRespVO;
import com.crdtsever.admin.controller.vo.ShareLinkSummaryRespVO;
import com.crdtsever.admin.repository.dataobject.MemberProfileDO;
import com.crdtsever.admin.repository.dataobject.ShareLinkSummaryDO;
import java.time.Instant;

public final class AdminConvert {
    private AdminConvert() {}

    public static Member toMember(MemberProfileDO row) {
        var member = row.getMember();
        return new Member(
                member.getUserId(),
                row.getAccount(),
                row.getNickname(),
                member.getRole(),
                member.getJoinedAt());
    }

    public static MemberRespVO toResponse(Member member) {
        return new MemberRespVO(
                member.getUserId(),
                member.getAccount(),
                member.getNickname(),
                member.getRole(),
                member.getJoinedAt());
    }

    public static MemberPageRespVO toResponse(MemberPage page) {
        var items = page.getItems().stream().map(AdminConvert::toResponse).toList();
        return new MemberPageRespVO(items, page.getTotal(), page.getPage(), page.getPageSize());
    }

    public static ShareLinkSummary toSummary(ShareLinkSummaryDO row) {
        return new ShareLinkSummary(
                row.getLinkId(),
                row.getRole(),
                row.getCreatedAt(),
                row.getExpiresAt() == null ? null : Instant.ofEpochMilli(row.getExpiresAt()));
    }

    public static ShareLinkSummaryRespVO toResponse(ShareLinkSummary link) {
        return new ShareLinkSummaryRespVO(
                link.getLinkId(), link.getRole(), link.getCreatedAt(), link.getExpiresAt());
    }

    public static ShareLinkRespVO toResponse(ShareLink link) {
        return new ShareLinkRespVO(
                link.getLinkId(),
                link.getScope(),
                link.getToken(),
                link.getRole(),
                link.getExpiresAt());
    }

    public static DocumentGrantRespVO toResponse(DocumentGrant grant) {
        return new DocumentGrantRespVO(
                grant.getDocumentToken(), grant.getUserId(), grant.getRole(), grant.getExpiresAt());
    }

    public static AccessDecisionRespVO toResponse(AccessDecision decision) {
        return new AccessDecisionRespVO(decision.getUserId(), decision.getRole());
    }
}
