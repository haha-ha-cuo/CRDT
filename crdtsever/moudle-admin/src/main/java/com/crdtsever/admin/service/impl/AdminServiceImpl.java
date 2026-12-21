package com.crdtsever.admin.service.impl;

import static org.springframework.http.HttpStatus.*;

import com.crdtsever.admin.api.dto.AccessDecision;
import com.crdtsever.admin.api.dto.DocumentGrant;
import com.crdtsever.admin.api.dto.Member;
import com.crdtsever.admin.api.dto.MemberPage;
import com.crdtsever.admin.api.dto.ShareLink;
import com.crdtsever.admin.api.dto.ShareLinkSummary;
import com.crdtsever.admin.config.AdminProperties;
import com.crdtsever.admin.convert.AdminConvert;
import com.crdtsever.admin.repository.MemberRepository;
import com.crdtsever.admin.repository.ShareRepository;
import com.crdtsever.admin.repository.dataobject.ActiveLinkDO;
import com.crdtsever.admin.repository.dataobject.DocumentGrantDO;
import com.crdtsever.admin.repository.dataobject.DocumentShareLinkDO;
import com.crdtsever.admin.service.AdminService;
import com.crdtsever.file.api.DocumentAccess;
import com.crdtsever.user.api.UserIdentity;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class AdminServiceImpl implements AdminService {
    private final UserIdentity users;
    private final DocumentAccess documents;
    private final MemberRepository members;
    private final ShareRepository shares;
    private final AdminProperties properties;

    public AdminServiceImpl(
            UserIdentity users,
            DocumentAccess documents,
            MemberRepository members,
            ShareRepository shares,
            AdminProperties properties) {
        this.users = users;
        this.documents = documents;
        this.members = members;
        this.shares = shares;
        this.properties = properties;
    }

    @Override
    @Transactional(propagation = Propagation.SUPPORTS)
    public void requireService(String token) {
        String expected = properties.getNodeServiceToken();
        if (expected.isBlank()
                || token == null
                || !MessageDigest.isEqual(
                        expected.getBytes(StandardCharsets.UTF_8),
                        token.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(UNAUTHORIZED, "服务身份认证失败");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public MemberPage members(String documentId, String actorId, int page, int pageSize) {
        requireOwner(documentId, actorId);
        if (page < 1 || pageSize < 1 || pageSize > 100) {
            throw new ResponseStatusException(BAD_REQUEST, "分页参数不合法");
        }
        long total = members.count(documentId);
        var items =
                members.list(documentId, page, pageSize).stream()
                        .map(AdminConvert::toMember)
                        .toList();
        return new MemberPage(items, total, page, pageSize);
    }

    @Override
    public Member addMember(String documentId, String actorId, String account, String role) {
        documents.lockOwnedDocument(documentId, actorId);
        checkRole(role);
        String userId = users.requireAccountId(account);
        if (actorId.equals(userId)) {
            throw new ResponseStatusException(CONFLICT, "所有者不能作为成员添加");
        }
        try {
            members.add(documentId, userId, role);
        } catch (DuplicateKeyException ex) {
            throw new ResponseStatusException(CONFLICT, "成员已存在");
        }
        return member(documentId, userId);
    }

    @Override
    public Member changeRole(String documentId, String actorId, String userId, String role) {
        documents.lockOwnedDocument(documentId, actorId);
        checkRole(role);
        members.changeRole(documentId, userId, role);
        return member(documentId, userId);
    }

    @Override
    public void removeMember(String documentId, String actorId, String userId) {
        documents.lockOwnedDocument(documentId, actorId);
        if (!members.remove(documentId, userId)) {
            throw new ResponseStatusException(NOT_FOUND, "成员不存在");
        }
    }

    private void requireOwner(String documentId, String actorId) {
        if (!documents.requireActive(documentId, actorId).getOwnerId().equals(actorId)) {
            throw new ResponseStatusException(FORBIDDEN, "仅所有者可查询成员和分享链接");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShareLinkSummary> activeLinks(String documentId, String actorId) {
        requireOwner(documentId, actorId);
        return shares.activeLinks(documentId, System.currentTimeMillis()).stream()
                .map(AdminConvert::toSummary)
                .toList();
    }

    @Override
    public ShareLink createLink(String documentId, String actorId, String role, Instant expiresAt) {
        return configureLink(documentId, actorId, null, "signedIn", role, expiresAt, false);
    }

    @Override
    @Transactional(readOnly = true)
    public ShareLink currentLink(String documentId, String actorId) {
        requireOwner(documentId, actorId);
        var link = shares.current(documentId, System.currentTimeMillis()).orElse(null);
        if (link == null) return privateLink();
        if (link.getScope() == null)
            return new ShareLink(link.getLinkId(), "legacy", null, null, null);
        return new ShareLink(
                link.getLinkId(),
                link.getScope(),
                fixedToken(link.getLinkId()),
                link.getRole(),
                link.getExpiresAt() == null ? null : Instant.ofEpochMilli(link.getExpiresAt()));
    }

    @Override
    public ShareLink configureLink(
            String documentId,
            String actorId,
            String linkId,
            String scope,
            String role,
            Instant expiresAt,
            boolean reset) {
        documents.lockOwnedDocument(documentId, actorId);
        var current = shares.current(documentId, System.currentTimeMillis()).orElse(null);
        if (!Objects.equals(linkId, current == null ? null : current.getLinkId())) {
            throw new ResponseStatusException(CONFLICT, "链接已变更或过期，请刷新后重试");
        }
        if ("members".equals(scope)) {
            shares.closeLinks(documentId);
            return privateLink();
        }
        if (!"signedIn".equals(scope) && !"anyone".equals(scope)) {
            throw new ResponseStatusException(BAD_REQUEST, "访问范围无效");
        }
        checkRole(role);
        if (expiresAt != null) {
            expiresAt = expiresAt.truncatedTo(ChronoUnit.MILLIS);
            if (!expiresAt.isAfter(Instant.now())
                    || expiresAt.isAfter(Instant.ofEpochMilli(Long.MAX_VALUE))) {
                throw new ResponseStatusException(BAD_REQUEST, "分享链接过期时间无效");
            }
        }
        Long expiry = expiresAt == null ? null : expiresAt.toEpochMilli();
        boolean rotate = current == null || current.getScope() == null || reset;
        if (rotate) linkId = UUID.randomUUID().toString();
        String token = fixedToken(linkId);
        if (rotate) {
            shares.closeLinks(documentId);
            shares.create(
                    new DocumentShareLinkDO(
                            linkId,
                            scope,
                            documentId,
                            actorId,
                            ShareTokens.digest(token),
                            role,
                            expiry));
        } else {
            shares.configure(linkId, scope, role, expiry);
        }
        return new ShareLink(linkId, scope, token, role, expiresAt);
    }

    private ShareLink privateLink() {
        return new ShareLink(null, "members", null, null, null);
    }

    private String fixedToken(String linkId) {
        if (properties.getNodeServiceToken().isBlank()) {
            throw new ResponseStatusException(SERVICE_UNAVAILABLE, "未配置分享服务密钥");
        }
        return ShareTokens.fixed(properties.getNodeServiceToken(), linkId);
    }

    @Override
    public void changeLinkRole(String documentId, String actorId, String linkId, String role) {
        documents.lockOwnedDocument(documentId, actorId);
        checkRole(role);
        if (!shares.changeRole(documentId, linkId, role, System.currentTimeMillis())) {
            throw new ResponseStatusException(NOT_FOUND, "分享链接不存在或已失效");
        }
    }

    @Override
    public void revokeLink(String documentId, String actorId, String linkId) {
        documents.lockOwnedDocument(documentId, actorId);
        if (!shares.revoke(documentId, linkId)) {
            throw new ResponseStatusException(NOT_FOUND, "分享链接不存在或已撤销");
        }
    }

    @Override
    public DocumentGrant redeem(String documentId, String userId, String token) {
        if (token == null || token.isBlank()) {
            throw new ResponseStatusException(BAD_REQUEST, "缺少分享令牌");
        }
        long now = System.currentTimeMillis();
        ActiveLinkDO link =
                shares.lockLink(documentId, ShareTokens.digest(token), now)
                        .orElseThrow(() -> new ResponseStatusException(FORBIDDEN, "分享链接无效或已过期"));
        if (userId == null && !"anyone".equals(link.getScope())) {
            throw new ResponseStatusException(UNAUTHORIZED, "请登录后访问分享文档");
        }
        long expiresAt = Math.addExact(now, properties.getDocumentTokenTtl().toMillis());
        if (link.getExpiresAt() != null) {
            expiresAt = Math.min(expiresAt, link.getExpiresAt());
        }
        String documentToken = ShareTokens.issue();
        var grant =
                new DocumentGrantDO(
                        ShareTokens.digest(documentToken), link.getLinkId(), userId, expiresAt);
        shares.grant(grant, now);
        String actor =
                userId == null ? users.requireDocumentActor("Bearer guest", documentToken) : userId;
        String role = documents.requireActive(documentId, actor, documentToken).getRole();
        return new DocumentGrant(documentToken, actor, role, Instant.ofEpochMilli(expiresAt));
    }

    @Override
    @Transactional(readOnly = true)
    public AccessDecision authorize(String documentId, String userId, String documentToken) {
        String role = documents.requireActive(documentId, userId, documentToken).getRole();
        return new AccessDecision(userId, role);
    }

    private Member member(String documentId, String userId) {
        return members.find(documentId, userId)
                .map(AdminConvert::toMember)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "成员不存在"));
    }

    private static void checkRole(String role) {
        if (!"view".equals(role) && !"edit".equals(role)) {
            throw new ResponseStatusException(BAD_REQUEST, "角色仅支持 view 或 edit");
        }
    }
}
