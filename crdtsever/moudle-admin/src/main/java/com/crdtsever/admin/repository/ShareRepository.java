package com.crdtsever.admin.repository;

import com.crdtsever.admin.repository.dataobject.ActiveLinkDO;
import com.crdtsever.admin.repository.dataobject.DocumentGrantDO;
import com.crdtsever.admin.repository.dataobject.DocumentShareLinkDO;
import com.crdtsever.admin.repository.dataobject.ShareLinkSummaryDO;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ShareRepository {
    private static final RowMapper<ActiveLinkDO> ACTIVE_LINK =
            (rs, row) ->
                    new ActiveLinkDO(
                            rs.getString(1),
                            rs.getString(2),
                            rs.getString(3),
                            rs.getObject(4, Long.class));
    private final JdbcClient db;

    public ShareRepository(JdbcClient db) {
        this.db = db;
    }

    public List<ShareLinkSummaryDO> activeLinks(String documentId, long now) {
        return db.sql(
                        """
                SELECT 链接编号, 权限角色, 创建时间, 过期时间 FROM DocumentShareLink
                WHERE 文档编号 = ? AND 撤销时间 IS NULL AND (过期时间 IS NULL OR 过期时间 > ?)
                ORDER BY 创建时间 DESC, 链接编号
                """)
                .params(documentId, now)
                .query(
                        (rs, row) ->
                                new ShareLinkSummaryDO(
                                        rs.getString("链接编号"),
                                        rs.getString("权限角色"),
                                        rs.getTimestamp("创建时间").toInstant(),
                                        rs.getObject("过期时间", Long.class)))
                .list();
    }

    public void create(DocumentShareLinkDO link) {
        db.sql(
                        """
                INSERT INTO DocumentShareLink (链接编号, 文档编号, 创建者编号, 令牌摘要, 权限角色, 访问范围, 过期时间)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """)
                .params(
                        link.getLinkId(),
                        link.getDocumentId(),
                        link.getCreatorId(),
                        link.getTokenDigest(),
                        link.getRole(),
                        link.getScope())
                .param(link.getExpiresAt())
                .update();
    }

    public Optional<ActiveLinkDO> current(String documentId, long now) {
        return db.sql(
                        """
                SELECT 链接编号, 访问范围, 权限角色, 过期时间 FROM DocumentShareLink
                WHERE 文档编号 = ? AND 撤销时间 IS NULL AND (过期时间 IS NULL OR 过期时间 > ?)
                ORDER BY 创建时间 DESC, 链接编号 LIMIT 1
                """)
                .params(documentId, now)
                .query(ACTIVE_LINK)
                .optional();
    }

    public void closeLinks(String documentId) {
        db.sql(
                        "UPDATE DocumentShareLink SET 撤销时间 = CURRENT_TIMESTAMP(6) WHERE 文档编号 = ? AND 撤销时间 IS NULL")
                .param(documentId)
                .update();
    }

    public void configure(String linkId, String scope, String role, Long expiresAt) {
        if ("signedIn".equals(scope)) {
            db.sql("DELETE FROM DocumentGrant WHERE 链接编号 = ? AND 用户编号 IS NULL")
                    .param(linkId)
                    .update();
        }
        db.sql("UPDATE DocumentShareLink SET 访问范围 = ?, 权限角色 = ?, 过期时间 = ? WHERE 链接编号 = ?")
                .params(scope, role)
                .param(expiresAt)
                .param(linkId)
                .update();
    }

    public boolean changeRole(String documentId, String linkId, String role, long now) {
        return db.sql(
                                """
                UPDATE DocumentShareLink SET 权限角色 = ?
                WHERE 文档编号 = ? AND 链接编号 = ? AND 撤销时间 IS NULL
                  AND (过期时间 IS NULL OR 过期时间 > ?)
                """)
                        .params(role, documentId, linkId, now)
                        .update()
                == 1;
    }

    public boolean revoke(String documentId, String linkId) {
        return db.sql(
                                """
                UPDATE DocumentShareLink SET 撤销时间 = CURRENT_TIMESTAMP(6)
                WHERE 文档编号 = ? AND 链接编号 = ? AND 撤销时间 IS NULL
                """)
                        .params(documentId, linkId)
                        .update()
                == 1;
    }

    public Optional<ActiveLinkDO> lockLink(String documentId, String digest, long now) {
        return db.sql(
                        """
                SELECT 链接编号, 访问范围, 权限角色, 过期时间 FROM DocumentShareLink
                WHERE 文档编号 = ? AND 令牌摘要 = ? AND 撤销时间 IS NULL
                  AND (过期时间 IS NULL OR 过期时间 > ?) FOR UPDATE
                """)
                .params(documentId, digest, now)
                .query(ACTIVE_LINK)
                .optional();
    }

    public void grant(DocumentGrantDO grant, long now) {
        db.sql("DELETE FROM DocumentGrant WHERE 过期时间 <= ?").param(now).update();
        db.sql("INSERT INTO DocumentGrant (凭证摘要, 链接编号, 用户编号, 过期时间) VALUES (?, ?, ?, ?)")
                .params(grant.getTokenDigest(), grant.getLinkId())
                .param(grant.getUserId())
                .param(grant.getExpiresAt())
                .update();
    }

    public Optional<String> role(String documentId, String userId, String digest, long now) {
        return db.sql(
                        """
                SELECT l.权限角色 FROM DocumentGrant g JOIN DocumentShareLink l ON l.链接编号 = g.链接编号
                WHERE l.文档编号 = ? AND g.凭证摘要 = ? AND g.过期时间 > ?
                  AND (g.用户编号 = ? OR (g.用户编号 IS NULL AND l.访问范围 = 'anyone' AND ? = TRUE))
                  AND l.撤销时间 IS NULL AND (l.过期时间 IS NULL OR l.过期时间 > ?)
                """)
                .params(documentId, digest, now, userId, userId.startsWith("guest-"), now)
                .query(String.class)
                .optional();
    }
}
