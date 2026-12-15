package com.crdtsever.file.repository;

import com.crdtsever.file.repository.dataobject.DocumentAccessDO;
import com.crdtsever.file.repository.dataobject.DocumentDO;
import com.crdtsever.file.repository.dataobject.DocumentRows;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class DocumentRepository {
    private static final String FIELDS =
            """
            SELECT d.文档编号, d.文档标题, d.文档类型, d.所有者编号,
                   (SELECT 用户昵称 FROM UserAccount u WHERE u.用户编号 = d.所有者编号) AS owner_nickname,
                   CASE WHEN d.所有者编号 = :user THEN 'owner' ELSE m.权限角色 END AS user_role,
                   d.创建时间, d.修改时间, d.删除时间
            """;
    private static final String TABLES =
            """
            FROM Document d LEFT JOIN DocumentMember m
              ON d.文档编号 = m.文档编号 AND m.用户编号 = :user
            """;
    private static final RowMapper<DocumentAccessDO> MAPPER =
            (rs, row) -> {
                var deleted = rs.getTimestamp("删除时间");
                DocumentDO doc =
                        new DocumentDO(
                                rs.getString("文档编号"),
                                rs.getString("文档标题"),
                                rs.getString("文档类型"),
                                rs.getString("所有者编号"),
                                rs.getTimestamp("创建时间").toInstant(),
                                rs.getTimestamp("修改时间").toInstant(),
                                deleted == null ? null : deleted.toInstant());
                return new DocumentAccessDO(
                        doc, rs.getString("owner_nickname"), rs.getString("user_role"));
            };

    private final JdbcClient db;

    public DocumentRepository(JdbcClient db) {
        this.db = db;
    }

    public DocumentRows list(String userId, String keyword, String scope, int page, int size) {
        String condition =
                switch (scope) {
                    case "mine" -> "d.删除时间 IS NULL AND d.所有者编号 = :user";
                    case "shared" -> "d.删除时间 IS NULL AND d.所有者编号 <> :user AND m.用户编号 IS NOT NULL";
                    case "trash" -> "d.删除时间 IS NOT NULL AND d.所有者编号 = :user";
                    case "all" -> "d.删除时间 IS NULL AND (d.所有者编号 = :user OR m.用户编号 IS NOT NULL)";
                    default -> throw new IllegalArgumentException("未知文档范围");
                };
        String query =
                TABLES + " WHERE " + condition + " AND LOCATE(LOWER(:keyword), LOWER(d.文档标题)) > 0";
        var params = Map.of("user", userId, "keyword", keyword);
        long total = db.sql("SELECT COUNT(*) " + query).params(params).query(Long.class).single();
        var items =
                db.sql(FIELDS + query + " ORDER BY d.修改时间 DESC, d.文档编号 LIMIT :size OFFSET :offset")
                        .params(params)
                        .param("size", size)
                        .param("offset", (page - 1L) * size)
                        .query(MAPPER)
                        .list();
        return new DocumentRows(items, total);
    }

    public Optional<DocumentAccessDO> find(String id, String userId, boolean lock) {
        return db.sql(FIELDS + TABLES + " WHERE d.文档编号 = :id" + (lock ? " FOR UPDATE" : ""))
                .param("user", userId)
                .param("id", id)
                .query(MAPPER)
                .optional();
    }

    public void create(String id, String title, String type, String owner) {
        db.sql("INSERT INTO Document (文档编号, 文档标题, 文档类型, 所有者编号) VALUES (?, ?, ?, ?)")
                .params(id, title, type, owner)
                .update();
    }

    public void markContentChanged(String id) {
        db.sql("UPDATE Document SET 修改时间 = CURRENT_TIMESTAMP(6) WHERE 文档编号 = ?").param(id).update();
    }

    public void rename(String id, String title) {
        db.sql("UPDATE Document SET 文档标题 = ? WHERE 文档编号 = ?").params(title, id).update();
    }

    public void trash(String id) {
        db.sql("UPDATE Document SET 删除时间 = CURRENT_TIMESTAMP(6) WHERE 文档编号 = ?").param(id).update();
    }

    public void restore(String id) {
        db.sql("UPDATE Document SET 删除时间 = NULL WHERE 文档编号 = ?").param(id).update();
    }

    public void delete(String id) {
        db.sql("DELETE FROM Document WHERE 文档编号 = ?").param(id).update();
    }
}
