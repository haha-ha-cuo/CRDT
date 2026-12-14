package com.crdtsever.admin.repository;

import com.crdtsever.admin.repository.dataobject.DocumentMemberDO;
import com.crdtsever.admin.repository.dataobject.MemberProfileDO;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class MemberRepository {
    private static final String SELECT =
            """
            SELECT m.文档编号, m.用户编号, u.用户账号, u.用户昵称, m.权限角色, m.加入时间
            FROM DocumentMember m JOIN UserAccount u ON u.用户编号 = m.用户编号
            WHERE m.文档编号 = ?
            """;
    private static final RowMapper<MemberProfileDO> MAPPER =
            (rs, row) -> {
                var member =
                        new DocumentMemberDO(
                                rs.getString("文档编号"),
                                rs.getString("用户编号"),
                                rs.getString("权限角色"),
                                rs.getTimestamp("加入时间").toInstant());
                return new MemberProfileDO(member, rs.getString("用户账号"), rs.getString("用户昵称"));
            };

    private final JdbcClient db;

    public MemberRepository(JdbcClient db) {
        this.db = db;
    }

    public long count(String documentId) {
        return db.sql("SELECT COUNT(*) FROM DocumentMember WHERE 文档编号 = ?")
                .param(documentId)
                .query(Long.class)
                .single();
    }

    public List<MemberProfileDO> list(String documentId, int page, int size) {
        return db.sql(SELECT + " ORDER BY m.加入时间, m.用户编号 LIMIT ? OFFSET ?")
                .params(documentId, size, (page - 1L) * size)
                .query(MAPPER)
                .list();
    }

    public Optional<MemberProfileDO> find(String documentId, String userId) {
        return db.sql(SELECT + " AND m.用户编号 = ?")
                .params(documentId, userId)
                .query(MAPPER)
                .optional();
    }

    public void add(String documentId, String userId, String role) {
        db.sql("INSERT INTO DocumentMember (文档编号, 用户编号, 权限角色) VALUES (?, ?, ?)")
                .params(documentId, userId, role)
                .update();
    }

    public void changeRole(String documentId, String userId, String role) {
        db.sql("UPDATE DocumentMember SET 权限角色 = ? WHERE 文档编号 = ? AND 用户编号 = ?")
                .params(role, documentId, userId)
                .update();
    }

    public boolean remove(String documentId, String userId) {
        return db.sql("DELETE FROM DocumentMember WHERE 文档编号 = ? AND 用户编号 = ?")
                        .params(documentId, userId)
                        .update()
                == 1;
    }
}
