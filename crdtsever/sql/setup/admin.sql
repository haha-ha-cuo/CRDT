CREATE TABLE IF NOT EXISTS DocumentShareLink (
    链接编号 CHAR(36) PRIMARY KEY,
    文档编号 CHAR(36) NOT NULL,
    创建者编号 CHAR(36) NOT NULL,
    令牌摘要 CHAR(64) NOT NULL UNIQUE,
    权限角色 VARCHAR(8) NOT NULL CHECK (权限角色 IN ('edit', 'view')),
    访问范围 VARCHAR(12) CHECK (访问范围 IN ('signedIn', 'anyone')),
    创建时间 TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    过期时间 BIGINT NULL,
    撤销时间 TIMESTAMP(6) NULL,
    FOREIGN KEY (文档编号) REFERENCES Document (文档编号) ON DELETE CASCADE,
    FOREIGN KEY (创建者编号) REFERENCES UserAccount (用户编号)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

CREATE TABLE IF NOT EXISTS DocumentGrant (
    凭证摘要 CHAR(64) PRIMARY KEY,
    链接编号 CHAR(36) NOT NULL,
    用户编号 CHAR(36),
    过期时间 BIGINT NOT NULL,
    INDEX (过期时间),
    INDEX (用户编号, 过期时间),
    FOREIGN KEY (链接编号) REFERENCES DocumentShareLink (链接编号) ON DELETE CASCADE,
    FOREIGN KEY (用户编号) REFERENCES UserAccount (用户编号) ON DELETE CASCADE
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;
