-- 原链接的访问范围保留为空，仍然要求登录。
ALTER TABLE DocumentShareLink
    ADD COLUMN 访问范围 VARCHAR(12) CHECK (访问范围 IN ('signedIn', 'anyone')) AFTER 权限角色;

-- 匿名文档凭证不关联注册账号。
ALTER TABLE DocumentGrant
    MODIFY COLUMN 用户编号 CHAR(36) NULL,
    ADD INDEX (过期时间);

-- 保留原提交者外键，访客编辑使用独立编号。
ALTER TABLE DocumentUpdate
    MODIFY COLUMN 提交者编号 CHAR(36) NULL,
    ADD COLUMN 访客编号 CHAR(36) AFTER 提交者编号,
    ADD CHECK ((提交者编号 IS NULL) <> (访客编号 IS NULL));
