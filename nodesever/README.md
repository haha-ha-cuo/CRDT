# Yjs Node Server

`src/server.js` 是统一启动入口。实时协同和表格编辑共用一个 Node.js 进程、一个 `package.json` 和一个监听端口。

## 目录结构

```text
src/
├── server.js                 # 启动 HTTP 服务，协调模块启动和关闭
├── moudle-collaboration/      # 实时协同
│   ├── api/                  # 模块入口
│   ├── controller/           # WebSocket 接入与 Yjs 同步处理
│   ├── service/              # 连接生命周期
│   └── model/                # 房间和在线成员模型
├── moudle-spreadsheet/        # 表格编辑的服务端部分
│   ├── api/                  # 模块入口
│   ├── controller/           # 表格操作请求
│   ├── service/              # 表格数据处理与持久化
│   ├── model/                # Y.Doc 和 Y.Map 数据结构
│   └── convert/              # 增量与快照格式转换
├── client/                   # Spring Boot 内部接口
│   ├── admin.js              # 权限校验路径
│   └── history.js            # 增量和快照路径
├── config/                   # 服务配置
└── common/                   # 公共功能
```

业务模块沿用 Spring Boot 端的 `moudle-模块名` 命名，统一放在 `src/` 下，共用依赖和启动入口，不拆成独立 npm 包或进程。模块之间通过 `api/` 引用。

- `moudle-collaboration` 负责 WebSocket 接入、Yjs 同步和连接生命周期。
- `moudle-spreadsheet` 负责表格数据与持久化，预留表格操作、数据模型及增量与快照转换的职责；当前仅实现持久化资源的关闭，Yjs 同步和 LevelDB 存取仍由 `@y/websocket-server` 执行。
- `client/`、`config/` 和 `common/` 是共享基础目录，不作为业务模块。用户、文档权限和历史版本业务仍由 Spring Boot 负责。

`client/` 按 [API 接口规范](../docs/api/API接口规范.md) 生成内部请求路径，尚未发起 HTTP 调用。仅包含 `info.md` 的目录用于记录职责和数据约定。

## 启动

使用与前端相同的 Node.js 环境，例如 Node.js 22.12 或 24 LTS：

```sh
cd nodesever
npm ci
npm start
```

`npm start` 使用 Node.js 原生 `--env-file` 加载本目录的 `config.env`，无需安装额外依赖。修改配置后重启服务即可生效：

```dotenv
HOST=localhost
PORT=1234
YPERSISTENCE=./data
```

HTTP 访问 `http://localhost:1234` 返回 `okay` 可检查服务是否启动。前端配置见 `frontend/.env.example`，连接地址为 `ws://localhost:1234`。

| 环境变量       | 默认值      | 用途                                                              |
| -------------- | ----------- | ----------------------------------------------------------------- |
| `HOST`         | `localhost` | 监听地址；局域网联调时可设为 `0.0.0.0`                            |
| `PORT`         | `1234`      | WebSocket 与 HTTP 共用端口                                        |
| `YPERSISTENCE` | `./data`    | LevelDB 存储目录；相对于 `nodesever/`，部署时可用持久卷的绝对路径 |

shell 或部署环境中已有的同名环境变量优先于 `config.env`，可用于覆盖不同环境的连接参数。默认开启 LevelDB 持久化；如需仅使用内存，删除配置中的 `YPERSISTENCE` 行，并确保外部环境也未设置该变量。不要用空值替代删除。仅使用内存时，服务重启会丢失内存中的状态；浏览器 IndexedDB 独立保存其已收到的内容。

局域网客户端的 `VITE_YJS_WEBSOCKET_URL` 应填写服务机器的实际地址，不能填写客户端自己的 `localhost`。HTTPS 页面应通过支持 WebSocket Upgrade 的反向代理连接 `wss://` 地址。

## 版本与数据范围

- 前端使用 Yjs 13 和 `y-websocket` 3，服务端固定为兼容 Yjs 13 的 `@y/websocket-server` 0.1.1，避免升级到依赖 Yjs 14 预发布版的版本。
- 通过 npm overrides 统一使用 `ws` 8 和 `y-leveldb` 0.2，避免服务端旧的可选依赖重复安装。
- 当前每个房间对应整个前端工作区的一个 `Y.Doc`，包含表格目录及单元格。相同服务和房间下的客户端均可读写整个工作区。
- 此版本没有身份认证、房间权限或只读成员限制，适用于本地协作联调。公开部署前需对 WebSocket 握手和房间访问接入权限校验。

## 与 Spring Boot / MySQL 的边界

Spring Boot 负责用户、文档元数据、成员和分享权限；Node 负责 Yjs 二进制更新的接收、合并与广播。当前仅前端到 Node 的协作链路已接通，Node 尚未调用 Spring，LevelDB 也不是 MySQL 的副本。

后续与 `crdtsever/docs/database/数据库设计.md` 对接时，需要补充：

1. 按文档划分 `Y.Doc` 和房间，由 Spring 校验身份及文档成员权限。
2. Node 通过受保护的 Spring 内部接口读取快照和增量，并提交 Yjs 二进制更新；Spring 写入 `DocumentUpdate` / `DocumentSnapshot`。
3. 明确更新幂等标识、服务端序号、失败重试与落库确认。不能把界面 JSON 当作可恢复的 Yjs 状态，也不能将 WebSocket 已连接当作 MySQL 已保存。

图中的 Node 与 Spring 之间应补上“权限校验 / 文档更新持久化”的通信路径，再实现这部分接口。
