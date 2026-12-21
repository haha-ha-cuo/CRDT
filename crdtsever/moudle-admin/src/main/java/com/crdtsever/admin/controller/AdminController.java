package com.crdtsever.admin.controller;

import com.crdtsever.admin.controller.vo.DocumentGrantRespVO;
import com.crdtsever.admin.controller.vo.MemberAddReqVO;
import com.crdtsever.admin.controller.vo.MemberPageRespVO;
import com.crdtsever.admin.controller.vo.MemberRespVO;
import com.crdtsever.admin.controller.vo.MemberRoleReqVO;
import com.crdtsever.admin.controller.vo.ShareLinkCreateReqVO;
import com.crdtsever.admin.controller.vo.ShareLinkRedeemReqVO;
import com.crdtsever.admin.controller.vo.ShareLinkRespVO;
import com.crdtsever.admin.controller.vo.ShareLinkRoleReqVO;
import com.crdtsever.admin.controller.vo.ShareLinkSettingsReqVO;
import com.crdtsever.admin.controller.vo.ShareLinkSummaryRespVO;
import com.crdtsever.admin.convert.AdminConvert;
import com.crdtsever.admin.service.AdminService;
import com.crdtsever.user.api.UserIdentity;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/{documentId}")
public class AdminController {
    private final UserIdentity identity;
    private final AdminService admin;

    public AdminController(UserIdentity identity, AdminService admin) {
        this.identity = identity;
        this.admin = admin;
    }

    @GetMapping("/members")
    MemberPageRespVO members(
            @PathVariable String documentId,
            @RequestHeader(value = "Authorization", required = false) String auth,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        return AdminConvert.toResponse(
                admin.members(documentId, identity.requireUserId(auth), page, pageSize));
    }

    @PostMapping("/members")
    @ResponseStatus(HttpStatus.CREATED)
    MemberRespVO addMember(
            @PathVariable String documentId,
            @RequestHeader(value = "Authorization", required = false) String auth,
            @RequestBody MemberAddReqVO body) {
        return AdminConvert.toResponse(
                admin.addMember(
                        documentId,
                        identity.requireUserId(auth),
                        body.getAccount(),
                        body.getRole()));
    }

    @PutMapping("/members/{userId}")
    MemberRespVO changeRole(
            @PathVariable String documentId,
            @PathVariable String userId,
            @RequestHeader(value = "Authorization", required = false) String auth,
            @RequestBody MemberRoleReqVO body) {
        return AdminConvert.toResponse(
                admin.changeRole(documentId, identity.requireUserId(auth), userId, body.getRole()));
    }

    @DeleteMapping("/members/{userId}")
    void removeMember(
            @PathVariable String documentId,
            @PathVariable String userId,
            @RequestHeader(value = "Authorization", required = false) String auth) {
        admin.removeMember(documentId, identity.requireUserId(auth), userId);
    }

    @GetMapping("/share-links")
    List<ShareLinkSummaryRespVO> activeLinks(
            @PathVariable String documentId,
            @RequestHeader(value = "Authorization", required = false) String auth) {
        return admin.activeLinks(documentId, identity.requireUserId(auth)).stream()
                .map(AdminConvert::toResponse)
                .toList();
    }

    @GetMapping("/share-links/current")
    ShareLinkRespVO currentLink(
            @PathVariable String documentId,
            @RequestHeader(value = "Authorization", required = false) String auth) {
        return AdminConvert.toResponse(admin.currentLink(documentId, identity.requireUserId(auth)));
    }

    @PutMapping("/share-links/current")
    ShareLinkRespVO configureLink(
            @PathVariable String documentId,
            @RequestHeader(value = "Authorization", required = false) String auth,
            @RequestBody ShareLinkSettingsReqVO body) {
        return AdminConvert.toResponse(
                admin.configureLink(
                        documentId,
                        identity.requireUserId(auth),
                        body.getLinkId(),
                        body.getScope(),
                        body.getRole(),
                        body.getExpiresAt(),
                        body.isReset()));
    }

    @PostMapping("/share-links")
    @ResponseStatus(HttpStatus.CREATED)
    ShareLinkRespVO createLink(
            @PathVariable String documentId,
            @RequestHeader(value = "Authorization", required = false) String auth,
            @RequestBody ShareLinkCreateReqVO body) {
        return AdminConvert.toResponse(
                admin.createLink(
                        documentId,
                        identity.requireUserId(auth),
                        body.getRole(),
                        body.getExpiresAt()));
    }

    @PutMapping("/share-links/{linkId}")
    void changeLinkRole(
            @PathVariable String documentId,
            @PathVariable String linkId,
            @RequestHeader(value = "Authorization", required = false) String auth,
            @RequestBody ShareLinkRoleReqVO body) {
        admin.changeLinkRole(documentId, identity.requireUserId(auth), linkId, body.getRole());
    }

    @DeleteMapping("/share-links/{linkId}")
    void revokeLink(
            @PathVariable String documentId,
            @PathVariable String linkId,
            @RequestHeader(value = "Authorization", required = false) String auth) {
        admin.revokeLink(documentId, identity.requireUserId(auth), linkId);
    }

    @PostMapping("/share-links/redeem")
    DocumentGrantRespVO redeem(
            @PathVariable String documentId,
            @RequestHeader(value = "Authorization", required = false) String auth,
            @RequestBody ShareLinkRedeemReqVO body) {
        return AdminConvert.toResponse(
                admin.redeem(
                        documentId,
                        auth == null ? null : identity.requireUserId(auth),
                        body.getToken()));
    }
}
