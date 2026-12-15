package com.crdtsever.admin.service;

import com.crdtsever.admin.api.AdminApi;
import com.crdtsever.admin.api.dto.ShareLinkSummary;
import java.util.List;

public interface AdminService extends AdminApi {
    List<ShareLinkSummary> activeLinks(String documentId, String actorId);
}
