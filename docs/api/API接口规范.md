# API 接口规范

业务 HTTP 接口统一以 **`/api/{模块名}`** 开头。例如，创建文档用 `POST /api/file`，查询文档用 `GET /api/file/{documentId}`。

本文是前端、Spring Boot 和 Node.js 后续开发的接口约定，表中的路由尚未实现。Spring Boot 本地默认地址为 `http://localhost:8080`。

## 1. 模块与路径

| 模块     | Maven 工程       | HTTP 前缀      | 职责                     |
| -------- | ---------------- | -------------- | ------------------------ |
| 用户管理 | `moudle-user`    | `/api/user`    | 注册、登录、个人信息     |
| 文档管理 | `moudle-file`    | `/api/file`    | 文档列表、元数据、回收站 |
| 权限管理 | `moudle-admin`   | `/api/admin`   | 文档成员、角色、分享链接 |
| 版本管理 | `moudle-history` | `/api/history` | 历史版本、快照、增量     |

- 模块名取 Java 业务包的最后一段，如 `com.crdtsever.file` 对应 `file`。路径不包含 Maven 工程前缀、`controller` 或 `impl`。
- 路径使用小写英文，多个单词用连字符连接，例如 `share-links`。集合用复数，资源编号放在对应资源之后，末尾不加 `/`。
- `GET` 查询，`POST` 创建或执行操作，`PUT` 完整设置，`PATCH` 局部修改，`DELETE` 删除或撤销。查询条件放在查询字符串中，`GET` 不带请求体。
- Spring 控制器在类上声明模块前缀，如 `@RequestMapping("/api/file")`，方法只声明后续路径，如 `@GetMapping("/{documentId}")`。模块间直接调用 Java `api` 包中的接口。
- 浏览器负责表格输入、公式、查找、筛选和格式设置。实时协同使用 Yjs WebSocket，见第 5 节。

## 2. 请求与响应

- JSON 请求使用 `Content-Type: application/json`，字段名用小驼峰。编号按字符串传输，时间用 UTC 的 ISO 8601 格式，如 `2026-12-14T08:30:00Z`。
- 除注册、登录外，用户接口通过 `Authorization: Bearer <accessToken>` 认证。服务端从登录身份确定操作人和新建文档的所有者。
- 列表分页使用 `page`（从 1 开始，默认 1）和 `pageSize`（默认 20，最大 100）。返回的 `data` 包含 `items`、`total`、`page`、`pageSize`。
- JSON 响应统一包含 `code`、`message`、`data`。成功时 `code` 为 `0`、`message` 为空字符串；没有返回数据时 `data` 为 `null`。失败使用对应的 HTTP 状态码，前端按 `code` 判断错误类型。

**创建文档**

```http
POST /api/file HTTP/1.1
Host: localhost:8080
Authorization: Bearer <accessToken>
Content-Type: application/json

{"title":"产品迭代计划","type":"spreadsheet"}
```

成功响应 `201 Created`：

```json
{
  "code": 0,
  "message": "",
  "data": {
    "documentId": "d1001",
    "title": "产品迭代计划",
    "type": "spreadsheet",
    "role": "owner",
    "createdAt": "2026-12-14T08:30:00Z"
  }
}
```

失败响应 `403 Forbidden`：

```json
{
  "code": 40301,
  "message": "没有文档编辑权限",
  "data": null
}
```

| HTTP 状态码   | 业务码  | 含义                   |
| ------------- | ------- | ---------------------- |
| `200` / `201` | `0`     | 操作成功 / 资源已创建  |
| `400`         | `40001` | 请求参数不合法         |
| `401`         | `40101` | 未登录或登录凭证失效   |
| `403`         | `40301` | 当前用户无操作权限     |
| `404`         | `40401` | 资源不存在             |
| `409`         | `40901` | 账号重复或资源状态冲突 |
| `500`         | `50001` | 服务内部错误           |

## 3. 浏览器调用的 HTTP 接口

### 用户管理 `/api/user`

| 方法  | 路径                    | 用途                                | 请求字段                               |
| ----- | ----------------------- | ----------------------------------- | -------------------------------------- |
| POST  | `/api/user/register`    | 注册                                | `account`、`password`、可选 `nickname` |
| POST  | `/api/user/login`       | 登录，返回 `accessToken` 和用户信息 | `account`、`password`                  |
| POST  | `/api/user/logout`      | 注销当前登录凭证                    | —                                      |
| GET   | `/api/user/me`          | 获取个人信息                        | —                                      |
| PATCH | `/api/user/me`          | 修改个人信息                        | 按需提交 `nickname`、`email`、`phone`  |
| PUT   | `/api/user/me/password` | 修改密码                            | `currentPassword`、`newPassword`       |

### 文档管理 `/api/file`

| 方法   | 路径                               | 用途                         | 请求字段                                        |
| ------ | ---------------------------------- | ---------------------------- | ----------------------------------------------- |
| GET    | `/api/file`                        | 查询可访问的文档             | 查询参数 `keyword`、`scope`、`page`、`pageSize` |
| POST   | `/api/file`                        | 创建文档                     | `title`、`type`                                 |
| GET    | `/api/file/{documentId}`           | 获取文档元数据和当前用户角色 | —                                               |
| PATCH  | `/api/file/{documentId}`           | 重命名                       | `title`                                         |
| DELETE | `/api/file/{documentId}`           | 移到回收站                   | —                                               |
| POST   | `/api/file/{documentId}/restore`   | 从回收站还原                 | —                                               |
| DELETE | `/api/file/{documentId}/permanent` | 永久删除回收站中的文档       | —                                               |

`scope` 取 `all`（默认）、`mine`、`shared` 或 `trash`。例如 `GET /api/file?scope=mine&keyword=预算&page=1&pageSize=20`。文档标题去除首尾空白后为 1–120 个字符，当前 `type` 取 `spreadsheet`。

### 权限管理 `/api/admin`

| 方法   | 路径                                           | 用途                           | 请求字段                 |
| ------ | ---------------------------------------------- | ------------------------------ | ------------------------ |
| GET    | `/api/admin/{documentId}/members`              | 查询成员列表                   | 分页参数                 |
| POST   | `/api/admin/{documentId}/members`              | 按账号添加成员                 | `account`、`role`        |
| PUT    | `/api/admin/{documentId}/members/{userId}`     | 设置成员角色                   | `role`                   |
| DELETE | `/api/admin/{documentId}/members/{userId}`     | 移除成员                       | —                        |
| POST   | `/api/admin/{documentId}/share-links`          | 创建分享链接                   | `role`、可选 `expiresAt` |
| DELETE | `/api/admin/{documentId}/share-links/{linkId}` | 撤销分享链接                   | —                        |
| POST   | `/api/admin/{documentId}/share-links/redeem`   | 校验分享令牌，返回文档访问凭证 | `token`                  |

角色沿用前端的 `owner`（所有者）、`edit`（可编辑）、`view`（只读）。成员和分享链接只能授予 `edit` 或 `view`。仅所有者可管理成员、分享链接、文档名称和回收站。显式成员权限优先于分享链接权限。

### 版本管理 `/api/history`

| 方法 | 路径                                                     | 用途         | 请求字段 |
| ---- | -------------------------------------------------------- | ------------ | -------- |
| GET  | `/api/history/{documentId}/versions`                     | 查询历史版本 | 分页参数 |
| POST | `/api/history/{documentId}/versions`                     | 保存当前版本 | `name`   |
| GET  | `/api/history/{documentId}/versions/{versionId}`         | 查看指定版本 | —        |
| POST | `/api/history/{documentId}/versions/{versionId}/restore` | 恢复指定版本 | —        |

所有者和可编辑成员可以保存版本；仅所有者可恢复版本。恢复前先备份当前内容和格式。文档还原与版本恢复分别使用 `file` 和 `history` 的接口。

## 4. Node.js 调用的内部 HTTP 接口

内部接口统一放在 `/api/{模块名}/internal/` 下，使用独立的服务身份认证，仅供 Node.js 调用。文档权限由 Spring 校验，服务身份不能代替用户授权。

| 方法 | 路径                                                        | 用途                                                       |
| ---- | ----------------------------------------------------------- | ---------------------------------------------------------- |
| POST | `/api/admin/internal/{documentId}/authorize`                | 校验用户凭证和可选的文档访问凭证，返回 `userId`、`role`    |
| GET  | `/api/history/internal/{documentId}/snapshots/latest`       | 获取最新快照及截止序号 `throughSeq`，无快照时从序号 0 开始 |
| POST | `/api/history/internal/{documentId}/snapshots`              | 提交 `throughSeq`、`encodingVersion`、`snapshot`           |
| GET  | `/api/history/internal/{documentId}/updates?afterSeq={seq}` | 按服务端序号升序读取大于 `seq` 的增量                      |
| POST | `/api/history/internal/{documentId}/updates`                | 提交 `updateId`、`userId`、`update`，返回服务端序号 `seq`  |

`snapshot` 和 `update` 使用 Base64 编码的 Yjs 二进制数据。相同文档的同一 `updateId` 重试时返回原序号，不重复写入。Spring 在事务提交后确认保存；WebSocket 已连接不代表数据已落库。

## 5. 实时协作连接

当前连接地址为 `ws://localhost:1234/{room}`，一个房间对应整个工作区。后续按文档划分房间时，使用 `documentId` 作为房间名。Node.js 在加入房间前校验权限，只读连接只能接收文档更新，不能提交修改。

单元格内容和格式通过 Yjs 同步，在线成员与光标通过 Awareness 传递。并发写入同一单元格时由 Yjs 合并，服务端序号只用于增量读取和恢复。

相关文档：[需求说明](../requirement/需求说明.md) · [数据库设计](../../crdtsever/docs/database/数据库设计.md) · [Node 服务说明](../../nodesever/README.md)
