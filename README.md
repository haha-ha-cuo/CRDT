# CRDT 协作文档

当前版本是 Vue 3 和 Naive UI 构建的表格工作台，支持本地编辑，也可连接 Yjs Node Server 进行跨浏览器协作。新建菜单提供 Excel 表格入口，并预留 Word 文档入口。

## 启动前端

需要支持 Vite 的 Node.js 版本，例如 Node.js 22.12 或 24 LTS。在仓库根目录运行以下命令，打开 [http://localhost:5173](http://localhost:5173)。

```sh
cd frontend
npm ci
npm run dev
```

运行 `npm run build` 可生成前端静态文件。工作台只需要浏览器。

## 启动 Yjs 协作服务

按 [B/S 架构图](docs/image/B-S架构图.png)，前端通过 WebSocket 连接 `nodesever/` 交换 Yjs 更新，Spring Boot 负责业务 HTTP 接口和 MySQL 数据访问。Yjs 在浏览器和 Node 服务两端合并更新。

在单独的终端运行：

```sh
cd nodesever
npm ci
npm start
```

再启用前端协作配置并启动前端（已有 `.env` 时合并配置，不要覆盖）：

```sh
cd frontend
cp .env.example .env
npm run dev
```

`VITE_YJS_WEBSOCKET_URL` 默认示例为 `ws://localhost:1234`，`VITE_YJS_ROOM` 默认是 `crdt-spreadsheet-workspace-v1`。连接同一服务器、同一房间的浏览器共享整个工作区，包括表格列表和单元格；房间目前不是权限边界。前端顶部显示连接状态，断线时可继续编辑，重连后合并修改。修改这些环境变量后需要重启 Vite；生产构建需重新运行 `npm run build`。

未设置 `VITE_YJS_WEBSOCKET_URL` 时保持原有本地模式。协作模式的 IndexedDB 与原有本地数据隔离，也按服务器地址和房间隔离，避免自动上传原来的本地文档；切回原配置可再次看到对应数据。

当前服务用于本地联调，尚未接入 Spring 权限校验或 MySQL 文档增量存储。`npm start` 自动加载 [Node 配置文件](nodesever/config.env)，默认监听 `localhost:1234`，LevelDB 数据保存在 `nodesever/data/`；外部同名环境变量可覆盖文件配置。部署、配置及后续接口边界见 [Node 服务说明](nodesever/README.md)。

## 表格

- 每份表格有一张 40 行、16 列的工作表。双击单元格、按 Enter，或使用公式栏即可编辑。
- 支持四则运算、单元格和区域引用，以及 `SUM`、`AVERAGE` 等常用公式。比如在 B1 输入 `=SUM(A1:A3)`。
- 可将制表符分隔的多行数据粘贴到网格。导出为 `.xlsx` 时会保留单元格内容和公式。
- 内容保存在当前浏览器的 IndexedDB。用同一浏览器打开两个相同地址的标签页，可以实时看到对方的修改。开启 Yjs 协作服务后，不同浏览器或设备也可同步同一房间的数据。

## 启动后端

后端需要 JDK 25 和本机 MySQL。默认连接 `127.0.0.1:3306/crdt`，用户名为 `root`，密码为空。在新的本地环境中可以先运行以下命令创建数据库。

```sh
mysql -h 127.0.0.1 -P 3306 -u root -e 'CREATE DATABASE IF NOT EXISTS crdt CHARACTER SET utf8mb4'
```

从仓库根目录启动 Spring Boot，默认 HTTP 端口为 `8080`。

```sh
cd crdtsever
./mvnw spring-boot:run
```

可用 `SERVER_PORT` 修改 HTTP 端口。可用 `SPRING_DATASOURCE_URL`、`SPRING_DATASOURCE_USERNAME` 和 `SPRING_DATASOURCE_PASSWORD` 修改数据库连接。如果使用仓库的 `compose.yaml`，数据源用户名填 `crdt`，数据源密码填 Compose 的 `DB_PASSWORD` 值；如果修改了 `MYSQL_PORT`，同步调整 JDBC 地址中的端口。
