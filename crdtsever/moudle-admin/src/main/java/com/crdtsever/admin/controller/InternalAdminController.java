package com.crdtsever.admin.controller;

import com.crdtsever.admin.controller.vo.AccessDecisionRespVO;
import com.crdtsever.admin.convert.AdminConvert;
import com.crdtsever.admin.service.AdminService;
import com.crdtsever.user.api.UserIdentity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/internal")
public class InternalAdminController {
    private final AdminService admin;
    private final UserIdentity identity;

    public InternalAdminController(AdminService admin, UserIdentity identity) {
        this.admin = admin;
        this.identity = identity;
    }

    @PostMapping("/{documentId}/authorize")
    AccessDecisionRespVO authorize(
            @PathVariable String documentId,
            @RequestHeader(value = "X-Service-Token", required = false) String service,
            @RequestHeader(value = "Authorization", required = false) String auth,
            @RequestHeader(value = "X-Document-Token", required = false) String documentToken) {
        admin.requireService(service);
        return AdminConvert.toResponse(
                admin.authorize(
                        documentId,
                        identity.requireDocumentActor(auth, documentToken),
                        documentToken));
    }
}
