package com.crdtsever.admin.api;

import com.crdtsever.admin.api.dto.AccessDecision;
import com.crdtsever.admin.api.dto.DocumentGrant;
import com.crdtsever.admin.api.dto.Member;
import com.crdtsever.admin.api.dto.MemberPage;
import com.crdtsever.admin.api.dto.ShareLink;
import java.time.Instant;

public interface AdminApi {
    void requireService(String token);

    MemberPage members(String documentId, String actorId, int page, int pageSize);

    Member addMember(String documentId, String actorId, String account, String role);

    Member changeRole(String documentId, String actorId, String userId, String role);

    void removeMember(String documentId, String actorId, String userId);

    ShareLink createLink(String documentId, String actorId, String role, Instant expiresAt);

    void changeLinkRole(String documentId, String actorId, String linkId, String role);

    void revokeLink(String documentId, String actorId, String linkId);

    DocumentGrant redeem(String documentId, String userId, String token);

    AccessDecision authorize(String documentId, String userId, String documentToken);
}
