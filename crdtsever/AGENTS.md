# 后端协作规范

本文件适用于 `crdtsever/`，同时遵循仓库根目录的 `AGENTS.md`。

## 项目结构

```text
CRDT/
├── AGENTS.md                         仓库通用协作规范
├── README.md                         项目说明与启动步骤
├── nodesever/                        Node.js 实时协作服务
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

## 业务与数据设计顺序

1. 按业务操作梳理输入、输出、调用者身份、角色限制、状态变化和失败条件。对照 [API 接口规范](../docs/api/API接口规范.md) 确认请求与响应字段。
2. 区分持久化字段、联表查询结果和计算值。例如文档角色随访问者变化，成员昵称从用户表读取，避免重复存储。
3. 确定实体、主外键、唯一约束、索引和删除行为，检查 1NF、2NF、3NF。先复核现有表能否满足需求，再决定是否建表或迁移。同步更新 [数据库设计](docs/database/数据库设计.md)。
4. 实现数据访问、服务和 HTTP 接口，验证关键业务流程与权限边界。变更接口时同步更新接口规范和调用方。

## 模块分层与依赖

| 包 | 职责与约束 |
| --- | --- |
| `api` | 根目录只放跨模块接口。其他模块通过这些接口调用业务能力，禁止直接依赖对方的 Service、实现类或 Repository。 |
| `api/dto` | 独立定义接口传递的 DTO。每个公开类型单独建文件，避免将数据类型嵌套在接口中。 |
| `controller` | 处理 HTTP 路由、请求头和参数，注入本模块的 Service 接口。业务规则与事务放在服务层。 |
| `controller/vo` | 按操作定义请求和响应对象，分别使用 `ReqVO` 和 `RespVO` 后缀。禁止直接将 DO 作为 HTTP 响应。 |
| `service` | 定义 `XxxService` 业务接口。与 API 共享的方法可通过接口继承复用声明。 |
| `service/impl` | `XxxServiceImpl` 实现对应接口，使用 `@Service` 注册，接口实现方法标注 `@Override`。在这里处理业务规则、权限判定和事务。 |
| `repository` | 使用 JDBC 读写数据库，依赖持久化对象或标量，避免依赖 HTTP VO 和业务 API 的返回类型。 |
| `repository/dataobject` | 定义读写所需的 DO 和联表查询结果。按查询用途选取字段，例如用户资料和密码校验分开查询。 |
| `convert` | 显式转换 DO、业务结果与响应 VO。禁止在响应中暴露密码哈希、凭证摘要和服务密钥。 |
| `config` | 按需绑定运行参数和注册 Spring Bean，具体规则见下节。 |

- VO、DTO、DO 和 JDBC 查询结果统一使用普通 `class`、私有字段和 Lombok `@Data`，配合 `@NoArgsConstructor`、`@AllArgsConstructor` 提供无参和全参构造器。使用标准 getter 和 setter 访问属性。调整字段顺序时同步核对全参构造器的调用方。
- 密码、密码哈希、令牌、凭证摘要、服务密钥和文档内容等字段使用 `@ToString.Exclude`。避免记录包含敏感数据的对象全文。
- 所有引用必须有真实声明和实现。跨模块引入接口时检查 Maven 依赖方向、Java 导入路径和 Spring Bean 注入，避免循环依赖。移动类型后同步修改所有引用。
- 已实现的包移除仅用于占位的 `package-info.java`。没有实际用途的目录无需创建。

## Config 层与运行配置

- 部署时可调的业务参数在 `application.yml` 中按 `crdt.<模块名>` 分组。使用模块内的 `XxxProperties` 和 `@ConfigurationProperties` 绑定，启动入口统一扫描。时长使用 `Duration`，在启动时校验有效范围。
- 需要统一创建的组件通过 `XxxConfig` 中的 `@Bean` 注册，使用构造器注入。Controller 和 Service 不直接读取环境变量或分散使用 `@Value`。
- 登录和文档凭证有效期允许配置。角色集合、文档类型、字段长度等固定业务规则留在业务层。修改密码编码参数前先设计旧哈希兼容方案。
- 服务密钥通过环境变量提供，禁止写入源码、前端配置和日志。内部接口同时校验服务身份与用户权限，未配置服务密钥时拒绝访问。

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

- 每轮修改 Java 代码后，在 `crdtsever/` 中运行 `./mvnw spotless:apply`，并审查差异，重点检查功能回归、异常处理和配置一致性。`verify` 阶段自动执行 Spotless 格式检查。
- 启动步骤或默认配置发生变化时，同步更新仓库根目录的 `README.md`。
- 后端代码或构建配置改动后，在 `crdtsever/` 中运行 `./mvnw verify`，并在交付时说明验证结果。
- 移动包、重命名类型或调整模块依赖时运行 `./mvnw clean verify`，排除旧编译产物干扰。
- 数据源或端口发生变化时，验证应用启动、监听端口和数据库连接。

## 测试

- 少测试，只做关键测试
- 不要做防御性编程

## 数据库设计

- 表名用大驼峰命名，表属性用中文
- 在适当地方设计存储过程以及触发器
