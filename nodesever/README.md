# Yjs 协作服务器

`src/server.js` 在同一端口提供 HTTP 和 WebSocket。默认监听 `localhost:1234`，可通过 `GET /health` 或 `GET /` 检查进程是否启动。健康检查返回 `okay`，不检查 Spring 或数据库连接。

## 启动

使用 Node.js 22.12 或 24 LTS。先按[本机验收说明](../README.md#日常本机验收)完成 MySQL 初始化和共享服务密钥配置，启动 Spring。在 `nodesever/` 首次执行 `npm ci`，之后运行 `npm start`。启动命令读取 `config.env` 和可选的 `../crdtsever/src/.env`，进程环境变量优先。缺少服务密钥时拒绝启动，不能回退到匿名房间。

每份文档使用独立房间。Spring 校验用户和角色并负责 MySQL 持久化。旧 LevelDB 不会被打开、清理或自动导入。前端开发服务器已配置同源代理，局域网验收只需开放前端端口。

| 环境变量 | 默认值 | 用途 |
| --- | --- | --- |
| `HOST` / `PORT` | `localhost` / `1234` | HTTP 与 WebSocket 监听地址 |
| `SPRING_BASE_URL` | `http://127.0.0.1:8080` | Spring 地址，不含 `/api` |
| `CRDT_NODE_SERVICE_TOKEN` | 未设置 | 仅服务端持有的内部鉴权密钥 |
| `SPRING_TIMEOUT_MS` | `5000` | 每次 Spring 调用的超时毫秒数 |
| `ROOM_CHECK_MS` | `15000` | 房间心跳、权限和恢复状态检查间隔，单位毫秒 |
| `SNAPSHOT_EVERY_UPDATES` | `100` | 距上次快照的已提交增量条数阈值 |

## Spring 模式接入

先使用 Spring 用户接口登录，取得 `accessToken`。访问分享链接时，先兑换 `documentToken`。使用同源反向代理将 `/collab/documents/` 转发到 Node 的 `/documents/`，将 `/collab/ws/` 转发到 Node 的根路径。生产环境使用 HTTPS/WSS，代理需支持 Upgrade、透传 WebSocket 子协议，日志须排除凭证请求头和子协议内容。

以下示例使用项目已有的 `WebsocketProvider` 和 Yjs。传入的 `documentId` 是 Spring 分配的文档编号。每次连接只同步这一份文档的内容和格式。

```js
const headers = { Authorization: `Bearer ${accessToken}` }
const protocols = ['gridly-v1', `bearer.${accessToken}`]
if (documentToken) {
  headers['X-Document-Token'] = documentToken
  protocols.push(`document.${documentToken}`)
}
const response = await fetch(`/collab/documents/${documentId}`, { headers })
if (!response.ok) throw new Error(`无法加载文档 (${response.status})`)
const { userId, role, generation } = await response.json()
const doc = new Y.Doc()
const websocketUrl = `${location.protocol === 'https:' ? 'wss' : 'ws'}://${location.host}/collab/ws`
const provider = new WebsocketProvider(websocketUrl, documentId, doc, {
  protocols,
  params: { generation: String(generation), role },
  disableBc: true,
})
```

- Node 直连 WebSocket 地址为 `ws://localhost:1234/{documentId}?generation={generation}`。非浏览器客户端可使用 HTTP 请求头 `Authorization` 与可选的 `X-Document-Token` 代替子协议列表。凭证不放入 URL。
- 客户端按服务器、用户、文档和 `generation` 隔离缓存。禁止复用整个工作区的 Y.Doc。角色为 `view` 时禁用本地编辑，允许查询和接收内容、发送光标。只读连接提交更新时会断开。
- 4400 表示消息格式不合法，4401 或 4403 需要重新检查身份与权限。4409 表示文档恢复或序号不一致，销毁旧 provider 和 Y.Doc，重新读取状态并加载；不要把旧内容提交到新版本。1011 表示房间加载或持久化失败，等待服务恢复后重连。
- 授权在握手时执行。每次落库由 Spring 再次校验，已有读连接的撤权和恢复通知依赖周期检查，有延迟。当前按单个 Node 实例设计，未实现跨实例广播。

## 同步与持久化

1. 首次进入房间时读取最新快照，按服务端序号分页重放后续增量。快照支持 Yjs V1 和 V2，WebSocket 增量与新快照使用 V1。
2. 同一房间串行处理文档读写。编辑时先在私有副本应用增量，使用固定的更新标识提交 Spring，确认后更新共享 Y.Doc 并广播。在线状态不写入历史。
3. 网络错误、超时和服务器错误最多额外重试两次。失败的修改不会广播，客户端应保留本地待同步数据。WebSocket 连通或完成首次同步不代表所有编辑已经落库。
4. 达到快照阈值或最后一个可编辑连接离开时提交快照。快照失败不影响已保存的增量。最后一个连接离开时释放房间，进程关闭时等待队列完成。
5. 单条入站 WebSocket 消息最多 8 MiB。服务没有与 Spring 并行的本地写入日志；进程异常退出时未确认的更新依赖客户端重连补传。

## 版本操作前确认

前端在保存或恢复版本前向当前连接发送单字节二进制帧 `0x04`。房间按顺序处理完此前提交的更新后，向原连接回传相同帧。前端收到确认后再请求 Spring 版本接口并携带当前 `generation`。断线或确认超时会中止版本操作。其他终端仍在输入或尚未发送的内容不在本次确认范围内。

## 模块职责

| 目录 | 职责 |
| --- | --- |
| `src/moudle-collaboration` | WebSocket 握手、Yjs 协议、连接和房间生命周期、权限复查与在线状态 |
| `src/moudle-spreadsheet` | 文档状态查询、快照和增量转换、加载与持久化 |
| `src/client` | 调用 Spring 鉴权与历史内部 HTTP 接口，统一处理凭证、超时和重试 |
| `src/config`、`src/common` | 运行参数、文档路径解析与异常类型 |

模块之间只通过 `api/` 调用。各模块的 `model/` 定义数据结构，`controller/` 处理请求，`convert/` 转换传输格式，`service/` 管理业务操作和对象生命周期。接口契约见 [API 接口规范](../docs/api/API接口规范.md)。
