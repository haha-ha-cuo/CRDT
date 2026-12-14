# CRDT 协作文档

Gridly 是使用 Vue 3、Naive UI 和 Lucide 构建的表格工作台，支持本地编辑，也可连接 Yjs Node Server 进行跨浏览器协作。首次打开空白本地访客工作区时会创建可编辑的示例表格。

后端 HTTP 接口统一使用 `/api/{模块名}` 前缀，路径、请求响应和错误码约定见 [API 接口规范](docs/api/API接口规范.md)。

## 启动前端

需要支持 Vite 的 Node.js 版本，例如 Node.js 22.12 或 24 LTS。在仓库根目录运行以下命令，打开 [http://localhost:5173](http://localhost:5173)。

```sh
cd frontend
npm ci
npm run dev
```

运行 `npm run build` 可生成前端静态文件。访客可直接在浏览器中编辑本地表格。

注册、登录和个人设置需要[启动 Spring 和 MySQL](#启动后端)，无需启动 Node 协作服务。开发时 Vite 将 `/api/user` 转发到 `http://127.0.0.1:8080`。后端地址有变化时可运行 `API_PROXY_TARGET=http://127.0.0.1:8081 npm run dev`。部署静态文件时请使用 HTTPS 并将同源的 `/api/user` 路径反向代理到 Spring。

点击侧栏底部「登录 / 注册」，选择「注册账号」。注册成功后账号会自动填入登录页，输入密码即可登录。登录凭证按标签页保存在 `sessionStorage`，刷新时通过 `GET /api/user/me` 恢复身份。点击昵称可以修改昵称、修改密码或退出登录。改密后所有设备需要重新登录。旧版浏览器账号和名下文档不会自动迁移到同名服务端账号。

## 启动 Yjs 协作服务

按 [B/S 架构图](docs/image/B-S架构图.png)，前端通过 WebSocket 连接 `nodesever/` （蹩脚的英语）交换 Yjs 更新，Spring Boot 负责业务 HTTP 接口和 MySQL 数据访问。Yjs 在浏览器和 Node 服务两端合并更新。

在单独的终端运行：

```sh
cd nodesever
npm ci
npm start
```

当前前端使用 Node 的本地工作区模式。启用前端协作配置并启动前端（已有 `.env` 时合并配置，不要覆盖）：

```sh
cd frontend
cp .env.example .env
npm run dev
```

`VITE_YJS_WEBSOCKET_URL` 默认示例为 `ws://localhost:1234`，`VITE_YJS_ROOM` 默认是 `crdt-spreadsheet-workspace-v1`。连接同一服务器、同一房间的浏览器同步整个工作区。前端顶部显示连接状态，断线时可继续编辑，重连后合并修改。修改这些环境变量后需要重启 Vite；生产构建需重新运行 `npm run build`。

协作模式下，访客创建的表格默认允许房间成员编辑，登录账号创建的表格默认仅自己可见。可在「分享」中设置成员、链接或房间的只读和编辑权限，三者按此顺序优先匹配。工作区的文档权限目前只在前端生效，Node 仍向房间成员同步全部数据。未启用协作服务时，分享链接仅适用于同一浏览器工作区。

未设置 `VITE_YJS_WEBSOCKET_URL` 时保持原有本地模式。协作模式的 IndexedDB 与原有本地数据隔离，也按服务器地址和房间隔离，避免自动上传原来的本地文档；切回原配置可再次看到对应数据。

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
- 内容保存在当前浏览器的 IndexedDB。用同一浏览器打开两个相同地址的标签页，可以实时看到对方的修改。开启 Yjs 协作服务后，不同浏览器或设备也可同步同一房间的数据。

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

当前前端已接入 Spring 用户接口，文档仍使用原有工作区存储。启动 Spring 不会自动导入浏览器或 LevelDB 的内容。Node 在 Spring 模式下定期检查权限与版本恢复状态。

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

可用 `SERVER_PORT` 修改 HTTP 端口。可用 `SPRING_DATASOURCE_URL`、`SPRING_DATASOURCE_USERNAME` 和 `SPRING_DATASOURCE_PASSWORD` 修改数据库连接。
