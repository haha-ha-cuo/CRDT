package com.crdtsever.admin.service;

import com.crdtsever.admin.api.AdminApi;
import com.crdtsever.admin.api.dto.ShareLink;
import com.crdtsever.admin.api.dto.ShareLinkSummary;
import java.time.Instant;
import java.util.List;

public interface AdminService extends AdminApi {
    ShareLink currentLink(String documentId, String actorId);

    ShareLink configureLink(
            String documentId,
            String actorId,
            String linkId,
            String scope,
            String role,
            Instant expiresAt,
            boolean reset);

    List<ShareLinkSummary> activeLinks(String documentId, String actorId);
}
