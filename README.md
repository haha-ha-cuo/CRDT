# CRDT 协作文档

Gridly 是使用 Vue 3、Naive UI 和 Lucide 构建的表格工作台。登录后可管理在线文档，通过 Yjs 和 Node 服务跨浏览器协作。

后端 HTTP 接口统一使用 `/api/{模块名}` 前缀，路径、请求响应和错误码约定见 [API 接口规范](docs/api/API接口规范.md)。

## 日常本机验收

首次使用先按下文初始化 MySQL，在 `frontend/` 和 `nodesever/` 分别执行一次 `npm ci`。之后从仓库根目录打开三个终端，各运行一条命令。无需创建 `.env` 或指定 IP。

| 服务 | 启动命令 | 默认地址 |
| --- | --- | --- |
| Spring | `cd crdtsever && ./mvnw spring-boot:run` | `127.0.0.1:8080` |
| Node | `cd nodesever && npm start` | `localhost:1234` |
| 前端 | `cd frontend && npm run dev` | `http://127.0.0.1:5173`，端口占用时自动顺延 |

打开 Vite 输出的 Local 地址。要验证两个浏览器之间的协作，可在另一终端再次运行前端命令。两个前端默认连接同一房间。若以前手动设置过 `VITE_YJS_WEBSOCKET_URL` 或 `VITE_YJS_ROOM`，请取消相应覆盖并重启前端。

### 局域网联调

仅在可信局域网内使用测试数据。Spring 继续使用默认启动命令，前端通过 Vite 代理访问 Spring。在 `nodesever/` 运行 `HOST=0.0.0.0 npm start`，在 `frontend/` 运行 `npm run dev -- --host 0.0.0.0`。两端都打开 Vite 输出的同一个 Network 地址。结束后重启这两个服务即可恢复本机默认配置。

## 启动前端

需要支持 Vite 的 Node.js 版本，例如 Node.js 22.12 或 24 LTS。在仓库根目录运行以下命令，打开终端提示的本机地址。

```sh
cd frontend
npm ci
npm run dev
```

运行 `npm run build` 可生成前端静态文件。进入工作台前需要登录。

账号和文档管理需要[启动 Spring 和 MySQL](#启动后端)。新建、导入和编辑表格还需[启动 Node 协作服务](#启动-yjs-协作服务)。开发时 Vite 将 `/api/user` 和 `/api/file` 转发到 `http://127.0.0.1:8080`。后端地址有变化时可运行 `API_PROXY_TARGET=http://127.0.0.1:8081 npm run dev`。部署静态文件时请使用 HTTPS 并将这两个同源路径反向代理到 Spring。

在登录页选择「注册账号」。注册成功后账号会自动填入登录页，输入密码即可登录。登录凭证按标签页保存在 `sessionStorage`，刷新时通过 `GET /api/user/me` 恢复身份。点击昵称可以修改昵称、修改密码或退出登录。改密后所有设备需要重新登录。旧版浏览器账号和名下文档不会自动迁移到同名服务端账号。

## 文档管理

登录后，新建、套用模板、导入和创建副本都会由 Spring 分配文档编号。文档列表、标题、角色和回收站状态保存在 MySQL。所有者可以重命名文档、移到回收站、还原或永久删除。打开「文档地址」时会重新校验权限，复制地址不会给其他账号授权。

单元格、格式和版本历史仍保存在当前 Yjs 工作区，星标保存在浏览器中。跨设备查看内容需要连接同一个协作房间。若只看到文档记录，请切回原浏览器或房间。所有者也可以在当前工作区创建空表，这不会取回其他工作区的内容。

文档列表仅使用 Spring 返回的记录。前端不再创建示例、展示旧版工作区文档或通过本地分享信息授予权限，已有浏览器数据不会自动删除或迁移。

### 断线与恢复

- 页面启动、回到前台、网络恢复时以及每 8 秒检查一次 `GET /api/user/me`。未登录时的 401 表示可以进入登录页。凭证失效时需要重新登录。
- 检测到 Spring 不可用后隐藏账号和文档，显示「重新连接」。恢复时先验证登录，再重新获取列表或校验当前文档。
- 只有 Node 不可用时，仍可管理文档列表。新建、导入和编辑需等待协作连接完成同步。重连后重新检查当前文档权限。
- 编辑中检测到断线时，未提交的单元格输入按账号和文档暂存在当前标签页的 `sessionStorage`。重新获得编辑权限后可按 Enter 确认或按 Esc 取消。关闭标签页会丢失该草稿。

## 启动 Yjs 协作服务

按 [B/S 架构图](docs/image/B-S架构图.png)，前端通过 WebSocket 连接 `nodesever/` （蹩脚的英语）交换 Yjs 更新，Spring Boot 负责业务 HTTP 接口和 MySQL 数据访问。Yjs 在浏览器和 Node 服务两端合并更新。

在单独的终端运行：

```sh
cd nodesever
npm ci
npm start
```

当前前端使用 Node 的本地工作区模式。本机通过 `localhost`、`127.0.0.1` 或 `[::1]` 打开页面时，协作连接统一使用 `localhost:1234`。其他地址使用页面所在主机的 1234 端口。HTTP 使用 `ws`，HTTPS 使用 `wss`。房间默认是 `crdt-spreadsheet-workspace-v1`。需要指定协作地址或房间时，可参考 [frontend/.env.example](frontend/.env.example) 在 `frontend/.env` 设置 `VITE_YJS_WEBSOCKET_URL` 和 `VITE_YJS_ROOM`。修改后重启 Vite，生产构建需重新运行 `npm run build`。

**仅在可信环境中联调。** Spring 会校验账号文档的列表和管理操作，但当前 Node 工作区模式仍向房间内所有客户端同步全部表格内容，尚未按文档隔离。请使用测试数据。

IndexedDB 按协作服务器地址和房间缓存表格内容。打开文档需通过 Spring 权限检查并完成 Node 同步。

`npm start` 自动加载 [Node 配置文件](nodesever/config.env)，默认监听 `localhost:1234`。未设置 Spring 地址和服务密钥时，Node 使用本地 LevelDB 存储整个工作区，不校验身份，仅用于本地联调。

**按文档协作**需要先按下方步骤执行四个 SQL 文件并启动 Spring。在两个服务进程中设置同一个 `CRDT_NODE_SERVICE_TOKEN`，然后在 `nodesever/` 中运行 `SPRING_BASE_URL=http://127.0.0.1:8080 npm start`。Node 会按文档鉴权，通过 Spring 存取增量和快照。前端尚未切换到按文档连接，不能直接把当前工作区地址指向此模式。连接示例和恢复流程见 [Node 服务说明](nodesever/README.md)。

## 表格

- 每份表格有一张 40 行、16 列的工作表。双击单元格、按 Enter，或使用公式栏即可编辑。
- 支持四则运算、单元格和区域引用，以及 `SUM`、`AVERAGE`、`MAX`、`MIN`、`COUNT`。选中结果单元格后点击「Σ」选择函数，或输入 `=SUM(`，再拖选数据区域并按 Enter。按 Esc 可取消。
- 左键拖选区域可在底部查看统计。也可先拖选再点击「Σ」选择函数，按 Enter 将结果写入选区下方或右侧的空格。拖动选区右下角蓝色方块可复制内容和格式、延续等差数列或按相对引用填充公式。
- 点击行号选中整行，拖动或按住 Shift 选择区域，可统一设置文本、整数、浮点数及样式。工具栏支持关键词筛选，`Ctrl/⌘ + F` 可查找。
- 支持复制、粘贴区域，导入 `.xlsx`、`.xls` 或 `.csv` 的第一张工作表（最多 40 行、16 列）。导出 `.xlsx` 时保留单元格内容和公式。
- 在「版本历史」中手动保存和查看版本，所有者可恢复版本。恢复前会自动备份当前内容和格式。
- 同一单元格使用 Yjs Map 合并更新：看到旧值后提交的新值覆盖旧值；并发写入按 Yjs 的客户端标识确定保留值，不按本机时间决定。
- 同一协作房间内的授权账号可通过 Node 实时同步表格内容。

## 启动后端

后端需要 JDK 25 和本机 MySQL。默认连接 `127.0.0.1:3306/crdt`，用户名为 `root`，密码为空。在新的本地环境中可以先运行以下命令创建数据库。

```sh
mysql -h 127.0.0.1 -P 3306 -u root -e 'CREATE DATABASE IF NOT EXISTS crdt CHARACTER SET utf8mb4'
mysql -h 127.0.0.1 -P 3306 -u root crdt < crdtsever/sql/setup/user.sql
mysql -h 127.0.0.1 -P 3306 -u root crdt < crdtsever/sql/setup/document.sql
mysql -h 127.0.0.1 -P 3306 -u root crdt < crdtsever/sql/setup/admin.sql
mysql -h 127.0.0.1 -P 3306 -u root crdt < crdtsever/sql/setup/history.sql
```

以上命令从仓库根目录执行。已有空库按顺序执行四个 SQL 文件。已初始化用户、文档和权限表的环境只需执行最后一条。

Spring 已提供用户管理 `/api/user`、文档元数据和回收站 `/api/file`、成员与分享链接管理 `/api/admin`、版本和协作存储 `/api/history`。保存版本会记录 MySQL 已收到的快照和后续增量。恢复前自动备份，恢复后协作端需要重新加载快照和增量。

当前前端已接入 Spring 用户和文档管理接口。启动 Spring 不会自动导入浏览器或 LevelDB 的内容。Node 在 Spring 模式下定期检查权限与版本恢复状态。

联调内部鉴权接口前，在 Spring 进程的环境变量 `CRDT_NODE_SERVICE_TOKEN` 中设置独立的随机服务密钥。未设置时内部鉴权请求一律返回 401，浏览器端接口仍可用。调用方须同时提交服务密钥和用户登录凭证，详见 [API 接口规范](docs/api/API接口规范.md)。不要把服务密钥放入前端配置。

可通过环境变量调整新签发凭证的有效期。使用带单位的时长，例如 `30m`、`2h` 或 `7d`，最短为 `1ms`。修改后重启 Spring 服务，已签发凭证保留原到期时间。

| 环境变量 | 默认值 | 用途 |
| --- | --- | --- |
| `CRDT_USER_TOKEN_TTL` | `7d` | 用户登录凭证有效期 |
| `CRDT_ADMIN_DOCUMENT_TOKEN_TTL` | `1h` | 文档访问凭证最长有效期，实际到期时间取该期限与分享链接到期时间中较早者 |

后端统一由 [CrdtseverApplication](crdtsever/src/main/java/com/crdtsever/CrdtseverApplication.java) 启动。`crdtsever/src/` 是启动模块，依赖用户、权限、文档和历史版本四个业务模块。从仓库根目录执行以下命令，默认 HTTP 端口为 `8080`。

```sh
cd crdtsever
./mvnw spring-boot:run
```

后端数据对象使用 Lombok `@Data`，父 POM 已配置编译期依赖和注解处理器。Java 代码由 Spotless 使用 Google Java Format 的 AOSP 风格统一格式化，采用四个空格缩进。

在 `crdtsever/` 中执行 `./mvnw spotless:apply` 可格式化全部模块的 Java 源码和测试，`./mvnw spotless:check` 仅检查格式。`./mvnw verify` 会构建、测试并检查格式，可执行 JAR 位于 `src/target/crdtsever-app-*.jar`。

Spring 默认只监听 `127.0.0.1`。可用 `SERVER_ADDRESS` 和 `SERVER_PORT` 修改监听地址和端口。可用 `SPRING_DATASOURCE_URL`、`SPRING_DATASOURCE_USERNAME` 和 `SPRING_DATASOURCE_PASSWORD` 修改数据库连接。
