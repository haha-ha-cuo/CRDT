package com.crdtsever.admin.service.impl;

import static org.springframework.http.HttpStatus.FORBIDDEN;

import com.crdtsever.admin.repository.ShareRepository;
import com.crdtsever.admin.service.ShareAccessService;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ShareAccessServiceImpl implements ShareAccessService {
    private final ShareRepository shares;

    public ShareAccessServiceImpl(ShareRepository shares) {
        this.shares = shares;
    }

    @Override
    public String requireRole(String documentId, String userId, String documentToken) {
        if (documentToken == null || documentToken.isBlank()) {
            throw new ResponseStatusException(FORBIDDEN, "没有文档访问权限");
        }
        return shares.role(
                        documentId,
                        userId,
                        ShareTokens.digest(documentToken),
                        System.currentTimeMillis())
                .orElseThrow(() -> new ResponseStatusException(FORBIDDEN, "文档访问凭证无效或已过期"));
    }
}
