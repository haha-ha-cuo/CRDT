# CRDT 协作文档

Gridly 是使用 Vue 3、Naive UI 和 Lucide 构建的表格工作台。登录后可管理在线文档，通过 Yjs 和 Node 服务跨浏览器协作。

后端 HTTP 接口统一使用 `/api/{模块名}` 前缀，路径、请求响应和错误码约定见 [API 接口规范](docs/api/API接口规范.md)。

## Docker 部署（Linux x86_64）

在仓库根目录运行以下命令。Docker Compose 会自动合并 `compose.yaml` 和 `compose.override.yaml`，从源码构建前端、Spring、Node 协作服务和 MySQL 8.4 四个镜像。首次构建需要联网，ARM 主机需要支持运行 `linux/amd64` 镜像。

```sh
docker compose up -d --build --wait
```

在使用 Colima 的 Mac 上，如果宿主机缺少 Compose 或 Buildx 插件，启动 Colima 后可在仓库根目录运行 `colima ssh -- docker compose up -d --build --wait`。下文的 `docker compose build` 同样可替换为 `colima ssh -- docker compose build`。导出镜像时，宿主机的 Docker CLI 需连接到同一个 Colima 实例。

默认入口为 [http://127.0.0.1:8088](http://127.0.0.1:8088)。Nginx 统一代理公开 API 和协作 WebSocket，MySQL、Spring 和 Node 均未发布主机端口。可信局域网测试时，在启动命令前加 `GRIDLY_BIND=0.0.0.0 GRIDLY_PORT=8088`。公网使用前请配置 HTTPS 和访问控制。

首次启动时，`init` 生成数据库密码和服务密钥，正常退出码为 0。MySQL 在新数据卷中执行 `crdtsever/sql/setup/` 下的四份建表文件，初始没有账号和文档。已有数据卷会保留原数据，不会自动执行迁移。用 `docker compose ps -a` 检查状态，用 `docker compose down` 停止。备份或迁移时请同时保留数据库卷和三个密钥卷，`down -v` 会删除这些卷。

### 升级已有的分享链接

从旧版升级时，先备份数据库、密钥卷和配置。对已建好旧版四组表的数据库执行一次 [分享权限迁移](crdtsever/sql/migration/20261216_share_access.sql)，再启动新版本。新建数据库直接使用最新版建表文件，无需迁移。以下命令从仓库根目录运行，连接当前 Compose 项目。

```sh
docker compose exec -T db sh -ec 'MYSQL_PWD="$(cat /keys/db/spring.datasource.password)" mysql -ugridly crdt' < crdtsever/sql/migration/20261216_share_access.sql
```

原有链接继续要求登录，并保留原来的权限及期限。旧令牌只存了摘要，无法再次复制。所有者首次保存新设置时，系统会提示确认替换全部旧链接。也可以直接关闭分享。

### 在项目根目录生成离线包

在 macOS 的 zsh 或 Bash 中运行以下命令。如果上一步已构建镜像，可以跳过 `docker compose build`。根目录的 `docker/` 已加入 Git 忽略列表，交付时只需上传该目录内的三个文件。镜像包不含数据库卷和运行时密钥。

```sh
(
  set -eo pipefail
  docker compose build
  mkdir -p docker
  cp compose.yaml docker/
  docker image save --platform linux/amd64 gridly-db:amd64 gridly-api:amd64 gridly-collab:amd64 gridly-web:amd64 | gzip -1 > docker/gridly-linux-amd64.tar.gz
  cd docker
  shasum -a 256 gridly-linux-amd64.tar.gz compose.yaml > SHA256SUMS
)
```

### 在服务器离线启动

将三个文件放到服务器的 `/opt/Gridly`，使用有 Docker 权限的账号执行以下命令。默认只允许服务器本机访问。

```sh
cd /opt/Gridly &&
  sha256sum -c SHA256SUMS &&
  docker load -i gridly-linux-amd64.tar.gz &&
  docker compose -f compose.yaml up -d --no-build --wait
```

## 日常本机验收

首次使用先按下文初始化 MySQL（包括 `history.sql`），在 `frontend/` 和 `nodesever/` 分别执行一次 `npm ci`。Spring 和 Node 需要同一个随机服务密钥。在仓库根目录执行一次下列命令，仅在本机生成配置，已有文件会保留。

```sh
(umask 077; set -C; printf 'CRDT_NODE_SERVICE_TOKEN=%s\n' "$(openssl rand -hex 32)" > crdtsever/src/.env)
```

`crdtsever/src/.env` 已被 Git 忽略，仅放这一个变量。已有文件时请确认包含该变量。从 IDEA 启动 Spring 时，工作目录可设为 `crdtsever/` 或 `crdtsever/src/`，两种方式都能读取这份文件。也可以直接为两个服务设置相同的环境变量 `CRDT_NODE_SERVICE_TOKEN`。不要把密钥放进前端目录、提交或日志。配置一次后，从仓库根目录打开三个终端，各运行一条命令。

| 服务 | 启动命令 | 默认地址 |
| --- | --- | --- |
| Spring | `cd crdtsever && ./mvnw spring-boot:run` | `127.0.0.1:8080` |
| Node | `cd nodesever && npm start` | `localhost:1234` |
| 前端 | `cd frontend && npm run dev` | `http://127.0.0.1:5173`，端口占用时自动顺延 |

打开 Vite 输出的 Local 地址。要验证双端协作，可在另一终端再次运行前端命令。两端登录同一账号并打开同一份表格即可同步。使用不同账号时，可在「分享」中邀请另一账号，然后在对方的「与我共享」中打开文档。

### 局域网联调

仅在可信网络中使用测试数据。Spring 和 Node 继续使用默认命令。仅在 `frontend/` 运行 `npm run dev -- --host 0.0.0.0`，两端打开 Vite 输出的 Network 地址。分享链接沿用当前页面的地址，供其他设备打开时请从 Network 地址创建链接。Vite 会代理 HTTP 和 WebSocket，无需对局域网开放 8080 和 1234 端口。

## 启动前端

需要支持 Vite 的 Node.js 版本，例如 Node.js 22.12 或 24 LTS。在仓库根目录运行以下命令，打开终端提示的本机地址。

```sh
cd frontend
npm ci
npm run dev
```

运行 `npm run build` 可生成前端静态文件。进入工作台前需要登录。

账号和文档管理需要[启动 Spring 和 MySQL](#启动后端)。新建、导入和编辑表格还需[启动 Node 协作服务](#启动-yjs-协作服务)。开发时 Vite 将 `/api/user`、`/api/file`、`/api/admin/{documentId}` 下的成员与分享链接接口及 `/api/history/{documentId}/versions` 下的版本接口转发到 `http://127.0.0.1:8080`。后端地址有变化时可运行 `API_PROXY_TARGET=http://127.0.0.1:8081 npm run dev`。部署静态文件时请使用 HTTPS，仅将这些公开接口转发到 Spring，禁止对外代理 `internal` 接口，并按下文配置协作代理。

在登录页选择「注册账号」。注册成功后账号会自动填入登录页，输入密码即可登录。同一浏览器的同源标签页通过 `localStorage` 共享登录凭证，新开分享链接时通过 `GET /api/user/me` 验证身份。关闭浏览器后凭证仍保留至退出或失效，共用设备上请主动退出。点击昵称可以修改昵称、修改密码或退出登录。退出会同步到其他同源标签页，改密后所有设备需要重新登录。旧版浏览器账号和名下文档不会自动迁移到同名服务端账号。

## 文档管理

登录后，新建、套用模板、导入和创建副本都会由 Spring 分配文档编号。文档列表、标题、角色和回收站状态保存在 MySQL。所有者可以重命名文档、移到回收站、还原或永久删除。打开「文档地址」时会重新校验权限，复制地址不会给其他账号授权。

每份文档对应一个 Y.Doc。单元格原值（含公式）和格式分别保存在 `cells`、`formats` 中。Node 先把增量交给 Spring 写入 MySQL，再广播给同一文档的其他连接。每累计 100 条增量或最后一位可编辑成员离开时生成快照。重开时从最新快照和后续增量还原。星标只保存在浏览器中。

文档列表仅使用 Spring 返回的记录。前端不再创建示例、展示旧版工作区文档或通过本地分享信息授予权限，已有浏览器数据不会自动删除或迁移。

### 分享与权限

文档所有者可在编辑器右上角或文档列表的「更多操作」中打开「分享」。

- 「成员管理」按注册账号直接添加成员，默认仅查看，可改为可编辑或移除。对方登录后在「与我共享」查看文档、所有者昵称和自己的权限。普通文档地址不会授予权限。
- 文档默认仅受邀成员可访问。选择「获得链接的登录用户」或「任何获得链接的人（免登录）」后，设置仅查看或可编辑，选择 1 天、7 天（默认）、30 天或永久，再点「保存设置」和「复制链接」。
- 每份文档有一个固定分享链接，可随时重新复制。调整读写权限、登录要求或到期时间后地址不变。「重置链接」会生成新地址，「关闭分享」恢复为仅受邀成员可访问。两者都会使原链接及对应访问凭证失效。
- 登录用户使用原身份，单独设置的成员权限优先。免登录链接可被转发，任何人都能以访客身份获取链接权限，包括退出登录后的成员。访客只进入当前表格，不能访问工作台、版本历史或分享设置。访客编辑会同步到服务器，不写入浏览器的 IndexedDB。
- 兑换成功后地址栏会移除分享令牌，临时凭证保存在当前标签页，默认最长 1 小时。凭证过期时重新打开原链接。链接访问不会将文档加入「与我共享」。
- 前端每 8 秒检查文档权限，Node 默认每 15 秒复查连接。角色变化会重新打开表格，失去访问权后关闭编辑器。Spring 在写入时再次校验权限。

### 版本历史

在表格右上角点击「版本历史」，或从文档列表的「更多操作」进入。

- 所有者和可编辑成员可以保存版本。名称可留空，默认按版本总数编号。每次保存前，浏览器先等待 Node 确认当前连接此前提交的编辑已写入 MySQL。
- 具有查看权限的登录用户可按时间翻页，查看创建者和只读表格。点击预览中的单元格可查看原值或公式。点击刷新按钮可获取其他人新保存的版本。
- 仅所有者可点击「恢复此版本」。恢复前自动生成「恢复前备份」，可再次恢复该备份。恢复保留文档名称、成员、分享权限及已有版本。
- 恢复后各端会重新加载表格。备份只包含服务端已经收到的编辑，其他设备的未提交输入和离线修改不会带入新版本。请先与协作者确认已完成编辑。

### 断线与恢复

- 登录用户在页面启动、回到前台、网络恢复时以及每 8 秒检查一次 `GET /api/user/me`。未登录时的 401 表示可以进入登录页。凭证失效时需要重新登录。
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

Node 读取 [config.env](nodesever/config.env) 和本机服务密钥，默认监听 `localhost:1234`，连接 `http://127.0.0.1:8080`。没有服务密钥时拒绝启动。浏览器先查询文档角色和恢复序号，再通过 WebSocket 子协议提交用户凭证。列表只检查服务可用性，打开、导出和复制时才按需连接文档。旧版匿名房间和 LevelDB 不再使用，历史数据不会自动迁移。

Vite 默认把下列路径转发到 Node，开发时可用 `COLLAB_PROXY_TARGET` 覆盖目标地址。生产部署也需要相同转发规则，WebSocket 路径需支持 Upgrade，透传子协议并避免记录凭证。

| 浏览器路径 | Node 路径 |
| --- | --- |
| `/collab/health` | `/health` |
| `/collab/documents/{documentId}` | `/documents/{documentId}` |
| `/collab/ws/{documentId}` | `/{documentId}`，保留查询参数 |

可编辑成员的 IndexedDB 缓存按服务地址、账号、文档编号和恢复序号隔离。只读成员仅加载服务端内容。每次重连都会重新鉴权，版本恢复后不合并旧缓存或旧草稿。连接成功不代表所有本地输入都已落库。详见 [Node 服务说明](nodesever/README.md)。

## 表格

- 每份表格有一张 40 行、16 列的工作表。双击单元格、按 Enter，或使用公式栏即可编辑。
- 支持四则运算、单元格和区域引用，以及 `SUM`、`AVERAGE`、`MAX`、`MIN`、`COUNT`。选中结果单元格后点击「Σ」选择函数，或输入 `=SUM(`，再拖选数据区域并按 Enter。按 Esc 可取消。
- 左键拖选区域可在底部查看统计。也可先拖选再点击「Σ」选择函数，按 Enter 将结果写入选区下方或右侧的空格。拖动选区右下角蓝色方块可复制内容和格式、延续等差数列或按相对引用填充公式。
- 点击行号选中整行，拖动或按住 Shift 选择区域，可统一设置文本、整数、浮点数及样式。工具栏支持关键词筛选，`Ctrl/⌘ + F` 可查找。
- 支持复制、粘贴区域，导入 `.xlsx`、`.xls` 或 `.csv` 的第一张工作表（最多 40 行、16 列）。导出 `.xlsx` 时保留单元格内容和公式。
- 同一单元格使用 Yjs Map 合并更新：看到旧值后提交的新值覆盖旧值；并发写入按 Yjs 的客户端标识确定保留值，不按本机时间决定。
- 同一协作房间内的授权账号和访客可通过 Node 实时同步表格内容。

## 启动后端

后端需要 JDK 25 和本机 MySQL。默认连接 `127.0.0.1:3306/crdt`，用户名为 `root`，密码为空。在新的本地环境中可以先运行以下命令创建数据库。

```sh
mysql -h 127.0.0.1 -P 3306 -u root -e 'CREATE DATABASE IF NOT EXISTS crdt CHARACTER SET utf8mb4'
mysql -h 127.0.0.1 -P 3306 -u root crdt < crdtsever/sql/setup/user.sql
mysql -h 127.0.0.1 -P 3306 -u root crdt < crdtsever/sql/setup/document.sql
mysql -h 127.0.0.1 -P 3306 -u root crdt < crdtsever/sql/setup/admin.sql
mysql -h 127.0.0.1 -P 3306 -u root crdt < crdtsever/sql/setup/history.sql
```

以上命令从仓库根目录执行。已有空库按顺序执行四个 SQL 文件。旧版完整数据库按上面的升级说明执行迁移。

Spring 已提供用户管理 `/api/user`、文档元数据和回收站 `/api/file`、成员与分享链接管理 `/api/admin`、版本和协作存储 `/api/history`。保存版本会记录 MySQL 已收到的快照和后续增量。恢复前自动备份，恢复后协作端需要重新加载快照和增量。

手动保存的版本通过 Spring 写入 `DocumentVersion`，关联基准快照和版本截止序号。旧版表格中 `versions` 数组的记录不会自动导入。

联调内部鉴权接口前，按[日常本机验收](#日常本机验收)为 Spring 和 Node 配置相同的服务密钥。固定链接使用该密钥生成，部署时须保持密钥稳定。如果更换密钥，请重置已有固定链接并重新分发。未设置时内部鉴权返回 401，固定链接的生成也会失败。内部请求须同时提交服务密钥和用户或访客凭证，详见 [API 接口规范](docs/api/API接口规范.md)。不要把服务密钥放入前端配置。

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
