package com.crdtsever.history.repository;

import com.crdtsever.history.repository.dataobject.DocumentVersionDO;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class VersionRepository {
    private static final String TABLES =
            """
            FROM DocumentVersion v JOIN DocumentSnapshot s ON v.快照编号 = s.快照编号
            JOIN UserAccount u ON u.用户编号 = v.创建者编号
            WHERE s.文档编号 = ?
            """;
    private static final String SELECT =
            """
            SELECT v.版本编号, v.快照编号, v.版本名称, v.创建者编号, u.用户昵称, v.创建时间, v.版本截止序号
            """
                    + TABLES;
    private static final RowMapper<DocumentVersionDO> MAPPER =
            (rs, row) ->
                    new DocumentVersionDO(
                            rs.getString("版本编号"),
                            rs.getLong("快照编号"),
                            rs.getString("版本名称"),
                            rs.getString("创建者编号"),
                            rs.getString("用户昵称"),
                            rs.getTimestamp("创建时间").toInstant(),
                            rs.getLong("版本截止序号"));

    private final JdbcClient db;

    public VersionRepository(JdbcClient db) {
        this.db = db;
    }

    public void save(
            String versionId, long snapshotId, long throughSeq, String name, String userId) {
        db.sql(
                        """
                INSERT INTO DocumentVersion (版本编号, 快照编号, 版本截止序号, 版本名称, 创建者编号)
                VALUES (?, ?, ?, ?, ?)
                """)
                .params(versionId, snapshotId, throughSeq, name, userId)
                .update();
    }

    public Optional<DocumentVersionDO> find(String id, String versionId) {
        return db.sql(SELECT + " AND v.版本编号 = ?").params(id, versionId).query(MAPPER).optional();
    }

    public long count(String id) {
        return db.sql("SELECT COUNT(*) " + TABLES).param(id).query(Long.class).single();
    }

    public List<DocumentVersionDO> list(String id, int page, int size) {
        return db.sql(SELECT + " ORDER BY v.创建时间 DESC, v.版本编号 DESC LIMIT ? OFFSET ?")
                .params(id, size, (page - 1L) * size)
                .query(MAPPER)
                .list();
    }
}
