# Yjs 协作服务器

`src/server.js` 在同一端口提供 HTTP 和 WebSocket。默认监听 `localhost:1234`，可通过 `GET /health` 或 `GET /` 检查进程是否启动。健康检查返回 `okay`，不检查 Spring 或数据库连接。

## 启动

使用 Node.js 22.12 或 24 LTS，在 `nodesever/` 执行 `npm ci`。启动命令加载 `config.env`，同名进程环境变量优先，修改后重启。

| 模式 | 启动方式 | 数据范围 |
| --- | --- | --- |
| 本地工作区 | 不设置 Spring 地址和服务密钥，运行 `npm start` | 与现有前端兼容，匿名访问整个工作区，默认写入 LevelDB。仅用于本地联调 |
| Spring 文档协作 | 同时设置下方两个变量，运行 `npm start` | 每份文档一个房间，Spring 校验用户和权限并负责 MySQL 持久化。Node 不打开 LevelDB |

Spring 模式下，先按[后端启动说明](../README.md#启动后端)初始化四个 SQL 文件。通过进程环境给 Spring 与 Node 注入同一个随机密钥 `CRDT_NODE_SERVICE_TOKEN`，再运行以下命令。不要把真实密钥写入仓库、前端配置或浏览器请求。

```sh
cd nodesever
SPRING_BASE_URL=http://127.0.0.1:8080 npm start
```

只设置地址或密钥之一会拒绝启动。Spring 连接失败时不会切换到匿名模式。当前 Vue 前端已接入 Spring 登录和文档管理，登录后才建立工作区连接，Node 断开时暂停编辑，重连并校验文档权限后恢复。表格内容仍在本地工作区按文档编号保存。切换到按文档模式还需在协作连接中提供登录凭证，按文档编号选择房间并隔离缓存。两种模式不会自动迁移数据。

| 环境变量 | 默认值 | 用途 |
| --- | --- | --- |
| `HOST` / `PORT` | `localhost` / `1234` | HTTP 与 WebSocket 监听地址 |
| `YPERSISTENCE` | `./data` | 仅本地模式使用。要使用内存存储，删除文件中该行并取消外部同名变量 |
| `SPRING_BASE_URL` | 未设置 | Spring 地址，不含 `/api` |
| `CRDT_NODE_SERVICE_TOKEN` | 未设置 | 仅服务端持有的内部鉴权密钥 |
| `SPRING_TIMEOUT_MS` | `5000` | 每次 Spring 调用的超时毫秒数 |
| `ROOM_CHECK_MS` | `15000` | 房间心跳、权限和恢复状态检查间隔，单位毫秒 |
| `SNAPSHOT_EVERY_UPDATES` | `100` | 距上次快照的已提交增量条数阈值 |

## Spring 模式接入

先使用 Spring 用户接口登录，取得 `accessToken`。访问分享链接时，先兑换 `documentToken`。使用同源反向代理将 `/documents/` 和 WebSocket 路径转发到 Node。生产环境使用 HTTPS/WSS，代理需支持 Upgrade、透传 WebSocket 子协议，日志须排除凭证请求头和子协议内容。

以下示例使用项目已有的 `WebsocketProvider` 和 Yjs。传入的 `documentId` 是 Spring 分配的文档编号。每次连接只同步这一份文档的内容和格式。

```js
const headers = { Authorization: `Bearer ${accessToken}` }
const protocols = ['gridly-v1', `bearer.${accessToken}`]
if (documentToken) {
  headers['X-Document-Token'] = documentToken
  protocols.push(`document.${documentToken}`)
}
const response = await fetch(`/documents/${documentId}`, { headers })
if (!response.ok) throw new Error(`无法加载文档 (${response.status})`)
const { userId, role, generation } = await response.json()
const doc = new Y.Doc()
const provider = new WebsocketProvider(websocketUrl, documentId, doc, {
  protocols,
  params: { generation: String(generation) },
  disableBc: true,
})
```

- WebSocket 地址为 `ws://localhost:1234/{documentId}?generation={generation}`。非浏览器客户端可使用 HTTP 请求头 `Authorization` 与可选的 `X-Document-Token` 代替子协议列表。凭证不放入 URL。
- 客户端按服务器、用户、文档和 `generation` 隔离缓存。禁止复用整个工作区的 Y.Doc。角色为 `view` 时禁用本地编辑，允许查询和接收内容、发送光标。只读连接提交更新时会断开。
- 4400 表示消息格式不合法，4401 或 4403 需要重新检查身份与权限。4409 表示文档恢复或序号不一致，销毁旧 provider 和 Y.Doc，重新读取状态并加载；不要把旧内容提交到新版本。1011 表示房间加载或持久化失败，等待服务恢复后重连。
- 授权在握手时执行。每次落库由 Spring 再次校验，已有读连接的撤权和恢复通知依赖周期检查，有延迟。当前按单个 Node 实例设计，未实现跨实例广播。

## 同步与持久化

1. 首次进入房间时读取最新快照，按服务端序号分页重放后续增量。快照支持 Yjs V1 和 V2，WebSocket 增量与新快照使用 V1。
2. 同一房间串行处理文档读写。编辑时先在私有副本应用增量，使用固定的更新标识提交 Spring，确认后更新共享 Y.Doc 并广播。在线状态不写入历史。
3. 网络错误、超时和服务器错误最多额外重试两次。失败的修改不会广播，客户端应保留本地待同步数据。WebSocket 连通或完成首次同步不代表所有编辑已经落库。
4. 达到快照阈值或最后一个可编辑连接离开时提交快照。快照失败不影响已保存的增量。最后一个连接离开时释放房间，进程关闭时等待队列完成。
5. 单条入站 WebSocket 消息最多 8 MiB。服务没有与 Spring 并行的本地写入日志；进程异常退出时未确认的更新依赖客户端重连补传。

## 模块职责

| 目录 | 职责 |
| --- | --- |
| `src/moudle-collaboration` | WebSocket 握手、Yjs 协议、连接和房间生命周期、权限复查与在线状态 |
| `src/moudle-spreadsheet` | 文档状态查询、快照和增量转换、加载与持久化 |
| `src/client` | 调用 Spring 鉴权与历史内部 HTTP 接口，统一处理凭证、超时和重试 |
| `src/config`、`src/common` | 运行参数、文档路径解析与异常类型 |

模块之间只通过 `api/` 调用。各模块的 `model/` 定义数据结构，`controller/` 处理请求，`convert/` 转换传输格式，`service/` 管理业务操作和对象生命周期。接口契约见 [API 接口规范](../docs/api/API接口规范.md)。
