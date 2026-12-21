# API 接口规范

业务 HTTP 接口统一以 **`/api/{模块名}`** 开头。例如，创建文档用 `POST /api/file`，查询文档用 `GET /api/file/{documentId}`。

Spring Boot 已实现用户、文档、权限和历史版本接口。本地默认地址为 `http://localhost:8080`。前端已接入 `/api/user`、`/api/file`、`/api/admin`、`/api/history` 和 Node 按文档协作，Node 通过内部接口向 MySQL 提交 Yjs 增量和快照。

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

账号支持 2–64 位字母、数字及 `_.@-`，去除首尾空格后转为小写。密码长度为 8–256，昵称最多 64 位，注册时留空默认使用账号。

注册返回 HTTP 201，和查询、修改资料一样，`data` 包含 `userId`、`account`、`nickname`、`email`、`phone`。修改资料时省略的字段保持原值，空字符串可清除邮箱或手机号。

登录返回的 `data` 包含 `accessToken` 和 `user`（上述个人信息）。凭证默认有效期为 7 天，可通过 `CRDT_USER_TOKEN_TTL` 调整。退出仅注销当前凭证，改密后所有设备需重新登录。

| 方法  | 路径                    | 用途                                | 请求字段                               |
| ----- | ----------------------- | ----------------------------------- | -------------------------------------- |
| POST  | `/api/user/register`    | 注册                                | `account`、`password`、可选 `nickname` |
| POST  | `/api/user/login`       | 登录，返回 `accessToken` 和用户信息 | `account`、`password`                  |
| POST  | `/api/user/logout`      | 注销当前登录凭证                    | —                                      |
| GET   | `/api/user/me`          | 获取个人信息                        | —                                      |
| PATCH | `/api/user/me`          | 修改个人信息                        | 按需提交 `nickname`、`email`、`phone`  |
| PUT   | `/api/user/me/password` | 修改密码                            | `currentPassword`、`newPassword`       |

### 文档管理 `/api/file`

前端登录后分页读取 `all` 和 `trash`，仅对接口返回的文档进行搜索、分类和排序。新建、导入和复制表格使用创建接口返回的 `documentId` 关联内容。打开文档或协作重连时调用详情接口确认当前角色。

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

文档详情允许持有有效文档凭证的访客读取，其余文档接口均需登录。列表和详情返回当前用户的角色 `role`、所有者编号 `ownerId` 和所有者昵称 `ownerNickname`，列表按修改时间倒序排列。`shared` 仅包含显式成员共享的文档，`trash` 仅包含自己删除的文档。移入回收站后详情返回 404，还原后恢复原成员权限。永久删除仅适用于回收站中的文档，并清除成员记录。状态冲突返回 409。文档接口不存储表格内容。

### 权限管理 `/api/admin`

| 方法   | 路径                                           | 用途                           | 请求字段                 |
| ------ | ---------------------------------------------- | ------------------------------ | ------------------------ |
| GET    | `/api/admin/{documentId}/members`              | 查询成员列表                   | 分页参数                 |
| POST   | `/api/admin/{documentId}/members`              | 按账号添加成员                 | `account`、`role`        |
| PUT    | `/api/admin/{documentId}/members/{userId}`     | 设置成员角色                   | `role`                   |
| DELETE | `/api/admin/{documentId}/members/{userId}`     | 移除成员                       | —                        |
| GET    | `/api/admin/{documentId}/share-links`          | 查询有效分享链接               | —                        |
| GET    | `/api/admin/{documentId}/share-links/current`  | 查看当前固定链接及设置         | —                        |
| PUT    | `/api/admin/{documentId}/share-links/current`  | 保存、重置或关闭固定链接       | 见下文                   |
| POST   | `/api/admin/{documentId}/share-links`          | 创建分享链接                   | `role`、可选 `expiresAt` |
| PUT    | `/api/admin/{documentId}/share-links/{linkId}` | 修改有效分享链接的权限         | `role`                   |
| DELETE | `/api/admin/{documentId}/share-links/{linkId}` | 撤销分享链接                   | —                        |
| POST   | `/api/admin/{documentId}/share-links/redeem`   | 校验分享令牌，返回文档访问凭证 | `token`                  |

角色沿用前端的 `owner`（所有者）、`edit`（可编辑）、`view`（只读）。成员和分享链接只能授予 `edit` 或 `view`。仅所有者可管理成员、分享链接、文档名称和回收站。显式成员权限优先于分享链接权限。

- 除匿名兑换外都要求 `Authorization: Bearer <accessToken>`。成员列表仅所有者可查，只列显式成员，返回 `userId`、`account`、`nickname`、`role`、`joinedAt`。添加成员返回 201，重复添加或添加所有者返回 409。
- 仅所有者可查询链接。返回按创建时间倒序的数组，仅含未撤销且未过期的链接。每项包含 `linkId`、`role`、`createdAt`、`expiresAt`，不返回令牌或摘要。
- 仅所有者可读写 `share-links/current`。响应含 `scope`、`linkId`、`role`、`expiresAt` 和 `token`。默认 `members` 仅限受邀成员，不发令牌。`legacy` 表示仍有旧版登录链接，无法恢复原令牌。保存新设置会替换全部旧链接。
- PUT 提交当前 `linkId`（首次为空）、`scope`、`role`、`expiresAt`（UTC 时间或空值，空值为永久）和可选布尔值 `reset`。链接已更换或过期返回 409。`signedIn` 要求登录，`anyone` 允许免登录，切回 `signedIn` 会撤销已有访客凭证。修改设置保留地址，`reset=true` 生成新链接，`members` 关闭分享。重置或关闭均使原链接及对应文档凭证失效。
- 兼容旧客户端的 POST 创建登录链接，返回 201，已有有效链接时返回 409。按 `linkId` 修改角色和撤销仍可用。
- 所有者修改链接权限成功返回 200。链接令牌和到期时间不变，已兑换的文档凭证在下次鉴权时使用新角色。链接不存在、已过期或已撤销时返回 404。
- 前端分享地址采用 `/?doc={documentId}#share={token}`，令牌随兑换请求体发送。成功后从地址栏移除令牌，文档凭证按账号和文档隔离保存在当前标签页，退出登录时清除。
- 以 `{"token":"<分享令牌>"}` 兑换 `documentToken`、`userId`、当前有效 `role` 和 `expiresAt`。登录用户沿用账号身份。匿名请求省略 Authorization，仅 `anyone` 允许匿名兑换，要求登录的链接返回 401，无效或过期返回 403。访客访问文档详情和协作服务时同时提交 `Authorization: Bearer guest` 与 `X-Document-Token`，访客编号由服务器派生，不签发账号会话。文档凭证绑定用户和文档，默认最长有效 1 小时，可通过 `CRDT_ADMIN_DOCUMENT_TOKEN_TTL` 调整，且不超过链接有效期。读取 `GET /api/file/{documentId}` 时通过请求头 `X-Document-Token` 提交该凭证。兑换不会自动加入成员列表。
- 撤销或过期后，链接和对应凭证均无法再授予访问权限。移除显式成员后，仍可凭有效分享授权访问。回收站中的文档不可访问，还原后重新按当前权限校验。

### 版本管理 `/api/history`

| 方法 | 路径                                                     | 用途         | 请求字段 |
| ---- | -------------------------------------------------------- | ------------ | -------- |
| GET  | `/api/history/{documentId}/versions`                     | 查询历史版本 | 分页参数 |
| POST | `/api/history/{documentId}/versions`                     | 保存当前版本 | `name`   |
| GET  | `/api/history/{documentId}/versions/{versionId}`         | 查看指定版本 | —        |
| POST | `/api/history/{documentId}/versions/{versionId}/restore` | 恢复指定版本 | —        |

所有者和可编辑成员可以保存版本；仅所有者可恢复版本。恢复前先备份当前内容和格式。文档还原与版本恢复分别使用 `file` 和 `history` 的接口。

- 所有请求携带用户登录凭证。通过链接访问时附带 `X-Document-Token`，角色优先级与文档详情一致。只读用户可以列出和查看版本。回收站文档不可读写。
- 保存时传入 `name`，去除首尾空白后为 1–120 个字符。成功返回 201，包含 `versionId`、`name`、`userId`、`creatorNickname`、`createdAt` 和 `throughSeq`。列表按创建时间降序返回相同的元数据。客户端应先确认所有待保存的更新已落库。
- 前端保存和恢复时均携带查询参数 `generation`（可选，兼容旧客户端）。后端在文档写锁内核对该值，若期间发生过恢复则返回 409，不创建版本或备份。客户端应重新加载协作房间。
- 详情返回 `version`、`snapshot` 和按序排列的 `updates`。以空白 Y.Doc 为起点，加载 `snapshot.snapshot`（空值跳过），再应用每个 `update`。快照的 `throughSeq` 可早于版本的 `throughSeq`，详情只包含两者之间的增量。
- 恢复在同一事务中生成“恢复前备份”并切换文档状态，返回 `backupVersionId`、`generation`、`latestSeq`。恢复只影响已保存的 Yjs 内容。文档名称、成员和授权均保持不变。恢复后必须用新 Y.Doc 重载，旧实例直接合并会保留恢复前的修改。

## 4. Node.js 调用的内部 HTTP 接口

内部接口统一放在 `/api/{模块名}/internal/` 下，使用独立的服务身份认证，仅供 Node.js 调用。文档权限由 Spring 校验，服务身份不能代替用户授权。

权限校验接口不需要请求体。发送 `X-Service-Token: <服务密钥>` 和 `Authorization: Bearer <accessToken>`，通过链接访问时附带 `X-Document-Token: <documentToken>`。访客使用 `Authorization: Bearer guest` 并必须提供对应文档凭证，服务密钥仍为必填项。Spring 和 Node 使用相同的环境变量 `CRDT_NODE_SERVICE_TOKEN`。密钥未配置、服务或用户认证失败均返回 401。无文档权限返回 403，已删除或不存在的文档返回 404。

| 方法 | 路径                                                        | 用途                                                       |
| ---- | ----------------------------------------------------------- | ---------------------------------------------------------- |
| POST | `/api/admin/internal/{documentId}/authorize`                | 校验用户凭证和可选的文档访问凭证，返回 `userId`、`role`    |
| GET  | `/api/history/internal/{documentId}/snapshots/latest`       | 获取最新快照及截止序号 `throughSeq`，无快照时从序号 0 开始 |
| POST | `/api/history/internal/{documentId}/snapshots`              | 提交 `throughSeq`、`encodingVersion`、`snapshot`、`generation` |
| GET  | `/api/history/internal/{documentId}/updates?afterSeq={seq}` | 按服务端序号升序读取大于 `seq` 的增量                      |
| POST | `/api/history/internal/{documentId}/updates`                | 提交 `updateId`、`userId`、`update`、`generation`，返回 `seq` |

`snapshot` 和 `update` 使用 Base64 编码的 Yjs 二进制数据。相同文档的同一 `updateId` 重试时返回原序号，不重复写入。Spring 在事务提交后确认保存；WebSocket 已连接不代表数据已落库。

内部历史请求使用与鉴权接口相同的请求头。读取需要文档访问权，写入需要所有者或编辑权限。Node 负责生成与校验 Yjs 数据，Spring 校验 Base64 并按原始字节保存。

1. 加载最新快照，返回 `throughSeq`、`encodingVersion`、`snapshot` 和 `generation`。初始状态为序号 0、编码版本 1、空快照和代号 0。恢复到空白状态时，快照仍可为空，以返回的序号为准。
2. 使用快照的 `throughSeq` 作为 `afterSeq`。响应的 `items` 每批最多 100 条，每条包含 `seq`、`updateId`、`userId` 和 `update`。用末条序号继续读取，直到达到 `latestSeq`。
3. 提交更新时 `userId` 必须与鉴权返回的用户或访客编号相符。`updateId` 为 1–128 个字符，不含首尾空白，前缀 `restore:` 由服务端保留。重复标识对应不同提交者或内容时返回 409。
4. 提交完整快照时 `encodingVersion` 为正整数，`throughSeq` 不得落后于现有快照或超前于已保存的最新序号。同一序号重复提交相同快照可成功，内容冲突返回 409。
5. 每次恢复会分配新的基准序号，作为 `generation`。写入时传入加载时取得的值，省略时按 0 处理。旧代号提交新数据，或读取游标早于恢复基准时返回 409。此时应重新加载快照和增量，禁止只替换代号后重发旧数据。

## 5. 实时协作连接

每份文档独立同步。浏览器通过同源代理访问 `/collab/documents/{documentId}` 和 `/collab/ws/{documentId}?generation={generation}&role={role}`，分别映射到 Node 的 `/documents/{documentId}` 和 `/{documentId}`。握手时如提供 `role`，必须与刚查询到的当前角色一致。该参数不授予权限。

先向 Node 发送 `GET /documents/{documentId}`，使用用户的 `Authorization` 和可选的 `X-Document-Token`。成功直接返回 `{documentId, userId, role, generation}`。浏览器 WebSocket 通过子协议列表传递 `gridly-v1`、`bearer.<accessToken>` 和可选的 `document.<documentToken>`。访客使用 `bearer.guest` 和 `document.<documentToken>`。服务端只协商 `gridly-v1`。非浏览器客户端也可通过相同 HTTP 请求头连接。浏览器不持有服务密钥。

前端在保存和恢复前，通过同一 WebSocket 发送单字节二进制帧 `0x04`。Node 按房间队列顺序处理，确认此前更新已持久化后向发送者回传 `0x04`。每个连接同时最多等待一个确认，断线或超时则中止这次版本请求。

读取角色为 `view` 时应禁用编辑。连接关闭码 4403 表示写入被拒绝或权限变化，4409 表示需要获取最新状态并用新的 Y.Doc 加载文档。参见 [Node 服务说明](../../nodesever/README.md)。

单元格内容和格式通过 Yjs 同步，在线成员与光标通过 Awareness 传递。并发写入同一单元格时由 Yjs 合并，服务端序号只用于增量读取和恢复。

相关文档：[需求说明](../requirement/需求说明.md) · [数据库设计](../../crdtsever/docs/database/数据库设计.md) · [Node 服务说明](../../nodesever/README.md)
