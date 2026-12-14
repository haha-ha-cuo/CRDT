package com.crdtsever.user.repository;

import com.crdtsever.user.repository.dataobject.UserAccountDO;
import com.crdtsever.user.repository.dataobject.UserCredentialsDO;
import com.crdtsever.user.repository.dataobject.UserSessionDO;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class UserRepository {
    private final JdbcClient db;

    public UserRepository(JdbcClient db) {
        this.db = db;
    }

    public void create(String id, String account, String nickname, String hash) {
        db.sql("INSERT INTO UserAccount (用户编号, 用户账号, 用户昵称, 用户密码) VALUES (?, ?, ?, ?)")
                .params(id, account, nickname, hash)
                .update();
    }

    public Optional<String> accountId(String account) {
        return db.sql("SELECT 用户编号 FROM UserAccount WHERE 用户账号 = ?")
                .param(account)
                .query(String.class)
                .optional();
    }

    public UserCredentialsDO lockAccount(String account) {
        return db.sql("SELECT 用户编号, 用户密码 FROM UserAccount WHERE 用户账号 = ? FOR UPDATE")
                .param(account)
                .query((rs, i) -> new UserCredentialsDO(rs.getString(1), rs.getString(2)))
                .optional()
                .orElse(null);
    }

    public UserAccountDO profile(String id) {
        return db.sql("SELECT 用户编号, 用户账号, 用户昵称, 用户邮箱, 用户手机号 FROM UserAccount WHERE 用户编号 = ?")
                .param(id)
                .query(
                        (rs, i) ->
                                new UserAccountDO(
                                        rs.getString(1),
                                        rs.getString(2),
                                        rs.getString(3),
                                        rs.getString(4),
                                        rs.getString(5)))
                .single();
    }

    public void update(String id, String nickname, String email, String phone) {
        db.sql(
                        """
                UPDATE UserAccount SET 用户昵称 = COALESCE(?, 用户昵称),
                    用户邮箱 = NULLIF(COALESCE(?, 用户邮箱), ''),
                    用户手机号 = NULLIF(COALESCE(?, 用户手机号), '') WHERE 用户编号 = ?
                """)
                .param(nickname)
                .param(email)
                .param(phone)
                .param(id)
                .update();
    }

    public void changePassword(String id, String hash) {
        db.sql("UPDATE UserAccount SET 用户密码 = ? WHERE 用户编号 = ?").params(hash, id).update();
        db.sql("DELETE FROM UserSession WHERE 用户编号 = ?").param(id).update();
    }

    public void startSession(UserSessionDO session, long now) {
        db.sql("DELETE FROM UserSession WHERE 用户编号 = ? AND 过期时间 <= ?")
                .params(session.getUserId(), now)
                .update();
        db.sql("INSERT INTO UserSession (用户编号, 凭证摘要, 过期时间) VALUES (?, ?, ?)")
                .params(session.getUserId(), session.getTokenDigest(), session.getExpiresAt())
                .update();
    }

    public String sessionOwner(String digest, long now) {
        return db.sql("SELECT 用户编号 FROM UserSession WHERE 凭证摘要 = ? AND 过期时间 > ?")
                .params(digest, now)
                .query(String.class)
                .optional()
                .orElse(null);
    }

    public void logout(String digest) {
        db.sql("DELETE FROM UserSession WHERE 凭证摘要 = ?").param(digest).update();
    }
}
