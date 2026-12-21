package com.crdtsever.history.repository;

import com.crdtsever.history.repository.dataobject.DocumentSnapshotDO;
import com.crdtsever.history.repository.dataobject.DocumentStateDO;
import com.crdtsever.history.repository.dataobject.DocumentUpdateDO;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class HistoryRepository {
    private static final String SNAPSHOTS =
            """
            SELECT 快照编号, 截止序号, 编码版本, 快照数据 FROM DocumentSnapshot WHERE 文档编号 = ?
            """;
    private static final String UPDATES =
            """
            SELECT 服务端序号, 更新标识, COALESCE(提交者编号, 访客编号) AS 提交者编号, 增量数据 FROM DocumentUpdate WHERE 文档编号 = ?
            """;
    private static final RowMapper<DocumentUpdateDO> UPDATE =
            (rs, row) ->
                    new DocumentUpdateDO(
                            rs.getLong("服务端序号"),
                            rs.getString("更新标识"),
                            rs.getString("提交者编号"),
                            rs.getBytes("增量数据"));
    private static final RowMapper<DocumentSnapshotDO> SNAPSHOT =
            (rs, row) ->
                    new DocumentSnapshotDO(
                            rs.getLong("快照编号"),
                            rs.getLong("截止序号"),
                            rs.getInt("编码版本"),
                            rs.getBytes("快照数据"));

    private final JdbcClient db;

    public HistoryRepository(JdbcClient db) {
        this.db = db;
    }

    public DocumentStateDO state(String id) {
        return db.sql("SELECT 最新序号, 恢复序号 FROM DocumentState WHERE 文档编号 = ?")
                .param(id)
                .query((rs, row) -> new DocumentStateDO(rs.getLong(1), rs.getLong(2)))
                .optional()
                .orElse(new DocumentStateDO(0, 0));
    }

    public void advance(String id, long latestSeq, long generation) {
        int changed =
                db.sql("UPDATE DocumentState SET 最新序号 = ?, 恢复序号 = ? WHERE 文档编号 = ?")
                        .params(latestSeq, generation, id)
                        .update();
        if (changed == 0) {
            db.sql("INSERT INTO DocumentState (文档编号, 最新序号, 恢复序号) VALUES (?, ?, ?)")
                    .params(id, latestSeq, generation)
                    .update();
        }
    }

    public Optional<DocumentUpdateDO> findUpdate(String id, String updateId) {
        return db.sql(UPDATES + " AND 更新标识 = ?").params(id, updateId).query(UPDATE).optional();
    }

    public void append(String id, DocumentUpdateDO update) {
        String actor = update.getUserId();
        boolean guest = actor.startsWith("guest-");
        db.sql(
                        """
                INSERT INTO DocumentUpdate (文档编号, 服务端序号, 更新标识, 提交者编号, 访客编号, 增量数据)
                VALUES (?, ?, ?, ?, ?, ?)
                """)
                .params(id, update.getSeq(), update.getUpdateId())
                .param(guest ? null : actor)
                .param(guest ? actor : null)
                .param(update.getUpdate())
                .update();
    }

    public List<DocumentUpdateDO> updates(String id, long after, long through, int limit) {
        return db.sql(UPDATES + " AND 服务端序号 > ? AND 服务端序号 <= ? ORDER BY 服务端序号 LIMIT ?")
                .params(id, after, through, limit)
                .query(UPDATE)
                .list();
    }

    public Optional<DocumentSnapshotDO> latest(String id) {
        return db.sql(SNAPSHOTS + " ORDER BY 截止序号 DESC, 快照编号 DESC LIMIT 1")
                .param(id)
                .query(SNAPSHOT)
                .optional();
    }

    public DocumentSnapshotDO snapshot(String id, long snapshotId) {
        return db.sql(SNAPSHOTS + " AND 快照编号 = ?").params(id, snapshotId).query(SNAPSHOT).single();
    }

    public void saveSnapshot(String id, long throughSeq, int encoding, byte[] data) {
        db.sql("INSERT INTO DocumentSnapshot (文档编号, 截止序号, 编码版本, 快照数据) VALUES (?, ?, ?, ?)")
                .params(id, throughSeq, encoding)
                .param(data)
                .update();
    }

    /** 从不可变历史区间重放增量，新序号紧跟恢复基准。 */
    public int replay(String id, long after, long through, long generation) {
        return db.sql(
                        """
                INSERT INTO DocumentUpdate (文档编号, 服务端序号, 更新标识, 提交者编号, 访客编号, 增量数据)
                SELECT 文档编号, 服务端序号 + ?, CONCAT('restore:', ?, ':', 服务端序号), 提交者编号, 访客编号, 增量数据
                FROM DocumentUpdate WHERE 文档编号 = ? AND 服务端序号 > ? AND 服务端序号 <= ?
                """)
                .params(generation - after, generation, id, after, through)
                .update();
    }
}
