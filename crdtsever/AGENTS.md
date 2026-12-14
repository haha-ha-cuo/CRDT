# 后端协作规范

本文件适用于 `crdtsever/`，同时遵循仓库根目录的 `AGENTS.md`。

## 项目结构

```text
CRDT/
├── AGENTS.md                         仓库通用协作规范
├── README.md                         项目说明与启动步骤
├── compose.yaml                      本地容器服务配置
├── frontend/                         Vue 3 与 Naive UI 前端
│   └── src/
│       ├── components/               页面与交互组件
│       ├── spreadsheet/              表格数据与公式逻辑
│       ├── storage/                  浏览器持久化与同步
│       └── styles/                   共用样式
└── crdtsever/                        Spring Boot 后端
    ├── AGENTS.md                     后端协作规范
    ├── pom.xml                       Maven 依赖与构建配置
    ├── mvnw / mvnw.cmd                Maven Wrapper 启动脚本
    ├── .mvn/                         Maven Wrapper 配置
    ├── sql/
    │   ├── setup/                    数据库初始化脚本
    │   └── migration/                数据库增量变更脚本
    ├── moudle-{user,admin,file,history}/
    │   └── src/main/java/com/crdtsever/<模块名>/
    │                                 各模块的业务代码
    ├── src/                          Spring Boot 统一启动模块
    │   ├── pom.xml                   依赖四个业务模块并打包可执行 JAR
    │   ├── main/
    │   │   ├── java/com/crdtsever/   应用入口
    │   │   └── resources/
    │   │       └── application.yml   后端运行配置
    │   └── test/java/com/crdtsever/
    │                                 后端测试代码
    └── target/                       Maven 构建产物
```

- 后端使用 Java 25、Spring Boot、JDBC 和 MySQL，通过 Maven Wrapper 构建。
- HTTP 接口、业务逻辑和数据库访问按职责组织，新增代码放在应用基础包下对应的职责包中。
- 运行配置统一放在 `src/main/resources/application.yml`，不同环境的连接参数和端口使用环境变量覆盖，真实密码放在环境变量中。

## 数据库 SQL

- `sql/` 下只允许保留现有的 `setup/` 和 `migration/` 两个目录，不新增其他目录或嵌套子目录。
- 数据库 SQL 脚本只能直接放在 `sql/setup/` 或 `sql/migration/` 中，不得散放在 `sql/` 根目录、`src/main/resources/` 或其他位置。
- `sql/setup/` 存放新环境所需的数据库、表结构和基础数据初始化脚本。
- `sql/migration/` 存放已有数据库的增量变更脚本，包括表结构调整和数据迁移。

## 注释规范

- 只编写功能注释，用于说明模块、类、方法、函数或 SQL 脚本的功能。
- 功能注释放在对应定义或脚本之前，保持简洁，不逐行复述实现逻辑。
- 不在方法体、函数体、代码块或 SQL 语句段内部插入注释，也不写行尾注释。
- 通过清晰命名和合理拆分表达实现逻辑，不用段内注释解释执行步骤。

## 脚本限制

- 项目中不得新增 Python 等额外脚本，也不得为临时处理、数据生成、迁移或辅助构建引入其他脚本文件。
- 构建与运行统一使用项目已有的 Maven Wrapper 和前端 npm 命令；数据库初始化与迁移使用上述两个 SQL 目录中的脚本。

## 修改与验证

- 每轮改动后，按模块现有风格格式化修改的文件，并审查差异，重点检查功能回归、异常处理和配置一致性。
- 启动步骤或默认配置发生变化时，同步更新仓库根目录的 `README.md`。
- 后端代码或构建配置改动后，在 `crdtsever/` 中运行 `./mvnw verify`，并在交付时说明验证结果。
- 数据源或端口发生变化时，验证应用启动、监听端口和数据库连接。

## 测试

- 少测试，只做关键测试
- 不要做防御性编程

## 数据库设计

- 表名用大驼峰命名，表属性用中文
- 注意检查数据库的1NF，2NF，3NF
- 在适当地方设计存储过程以及触发器
