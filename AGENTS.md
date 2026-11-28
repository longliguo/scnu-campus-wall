# 南海华师校园墙开发约定

项目维护者为 **llg**。Maven 项目坐标为 `edu.scnu:scnu-campus-wall:1.0.0-SNAPSHOT`，Java 根包为 `edu.scnu.campuswall`，编译目标为 Java 17。业务范围参见 `function.md`。

## 模块职责和依赖

| 模块后缀 | 职责 |
| --- | --- |
| `-app` | Spring Boot 启动入口、配置和装配，负责组合入站及出站适配器。 |
| `-trigger` | HTTP Controller、消息监听和任务入口。接收请求、校验输入、转换数据并调用用例或领域服务。 |
| `-api` | 对外契约、请求与响应 DTO、错误码。契约与传输数据独立于业务实现。 |
| `-case` | 跨领域用例、流程串联和事务边界。Java 包使用 `cases`，避免与关键字冲突。 |
| `-domain` | 领域模型、业务规则、领域服务和出站接口。 |
| `-infrastructure` | 实现领域出站接口，处理持久化、缓存、远程调用及技术配置。 |
| `-types` | 无特定领域归属的公共类型、异常及通用定义；有业务归属的类型留在所属领域，不因多处复用而公共化。 |

- 调用方向为 Trigger → Case → Domain。简单的单领域功能可由 Trigger 直接调用 Domain Service。对外 DTO 从 API 模块引入，入口层负责转换。
- Maven 依赖必须无环。Repository、Port 契约定义在 Domain，实现在 Infrastructure。Domain 禁止依赖 DAO、PO、技术客户端、外部 SDK 或 Infrastructure；外部 DTO、协议及状态码由适配器转换。
- 跨领域、跨聚合流程及事务由 Case 编排，优先复用领域服务。领域间可通过公开服务接口协作，禁止跨域访问 Repository 或绕过目标领域修改模型；Case、Trigger 禁止直接访问仓储及基础设施。跨域数据视图可由本领域出站接口表达。

## API 层

- DTO 按业务内聚性分组，通用或无需分组的类型保持独立；在分组类注释中说明边界和理由。
- 分组容器只组织类型，不兼作实际请求或响应对象。

## Domain 层

- 按独立业务能力组织 `domain/<领域>/`，不为公共类型、工具或技术机制建立领域，也不为目录齐全而补建模型、服务或仓储。模型按 `model/aggregate`、`model/entity`、`model/valobj` 划分。命令实体命名为 `XxxCommandEntity`，放在 `entity`，禁止另建 `model/command`。
- 聚合根维护聚合内一致性，禁止绕过聚合根修改内部对象；实体通过业务方法检查前置条件并改变状态；值对象按值表达含义并保持不可变，包括集合成员。聚合不得只是传参对象的集合。
- 服务接口 `IXxxService` 位于 `service`，实现 `XxxServiceImpl` 位于 `service/impl`。实体、聚合和值对象使用 `XxxEntity`、`XxxAggregate`、`XxxVO`，领域枚举值对象使用 `XxxEnumVO`。
- 数据访问接口 `IXxxRepository` 放在领域的 `adapter/repository`，外部调用接口 `IXxxPort` 放在领域的 `adapter/port`。契约使用领域类型和明确业务语义，不暴露 PO、DAO、底层查询对象或万能查询字符串，各实现须符合契约。仓储按职责划分，不限制一个领域只能有一个仓储。
- 按实际变化点使用策略、责任链、路由或模板，简单固定逻辑直接实现。策略、过滤器沿用 `IXxxStrategy`、`IXxxFilter` 命名；领域服务方法超过 60 行时检查职责拆分。
- 业务资格、限制和状态规则保留在 Domain；模型维护自身规则，领域服务按业务能力承担跨对象规则，禁止万能 Service，不将业务判断下放到基础设施。
- 命令对象仅表达一次业务操作的输入，保持简洁，不承担实体生命周期。

## Infrastructure 层

```text
infrastructure/
├── adapter/
│   ├── port/         XxxPort
│   └── repository/   XxxRepository
├── dao/              IXxxDao
│   └── po/           XxxPO
├── redis/            Redis 操作封装
├── gateway/          HTTP/RPC 客户端
│   └── dto/          XxxRequestDTO、XxxResponseDTO
└── config/           Bean 和技术配置
```

- 领域和基础设施的通信通过 Domain 定义的接口及 `adapter` 中的实现。Port 适配器只通过 `gateway` 发起远程调用。Repository 适配器通过 `dao` 和 `redis` 读写本地数据。
- DAO 和 PO 分别放在 `dao`、`dao/po`。Redis 操作放在 `redis`。Gateway 客户端和远程 DTO 分别放在 `gateway`、`gateway/dto`。启用 MyBatis 时，Mapper XML 位于 app 的 `src/main/resources/mybatis/mapper`。
- 使用 MyBatis 访问关系数据库。SQL 必须写在 Mapper XML 中并与对应 Mapper 接口关联；禁止在业务代码或 Java 注解中直接编写、拼接 SQL。
- DAO 按内聚的数据对象或持久化能力划分；标识查询归所属 DAO，禁止用 `CommonDao` 汇集无关职责。
- 方法采用 `get/list/count/insert/update/delete + 对象 + 必要条件`；软删除按实际更新命名。
- Mapper XML 可组装查询条件，禁止按业务类型切换操作对象或默认兜底到其他表。
- 本地开发环境开启 MyBatis SQL 查询日志，允许输出查询参数；不得将日志文件提交到 Git。其他环境的日志不得输出口令、令牌、连接串或个人敏感信息。
- `config` 只做技术配置。禁止创建 `persistent`、`scenario` 或另设通信包。禁止 Port 直接读写数据库或 Redis，禁止 Repository 直接访问 Gateway。

## Java 类型声明

- Java 后端禁止使用 `var`，业务代码和测试代码均须显式声明准确类型，包括局部变量、增强 for 循环、try-with-resources 资源变量及 Lambda 参数；集合与泛型保留完整类型参数，禁止用 `Object` 或原始类型代替准确类型。

## 接口与用例命名

- Trigger 按 `http`、`mq`、`job` 区分入口，类名使用 `XxxController`、`XxxListener`、`XxxJob`。
- API DTO 以 `DTO` 结尾，请求和响应分别使用 `XxxRequestDTO`、`XxxResponseDTO`。
- Case 接口使用 `IXxxCase`，实现使用 `XxxCaseImpl`，放在对应领域或业务能力的 `impl` 下。
- 数据库表名、列名使用下划线命名。金额一律使用精确类型，例如 `BigDecimal`。

## 变更与验证

- `src/main` 仅放正式运行所需代码。测试、测试替身、内存模拟实现、测试配置及测试数据放入对应模块的 `src/test`，不得为测试在正式代码中增加替代实现或环境分支；测试代码和资源不得进入正式构建产物。

- 开发、测试过程中的低频任务，默认使用独立工具实现和执行，不写入项目源码。若经评估，该任务可能需要在生产环境中执行，应先提出集成建议，说明必要性和影响范围，获得我的明确确认后，方可写入项目源码。

- 列表需求需评估数据规模。可能持续增长的列表，后端在数据库中完成筛选、稳定排序和分页，前端按需触底追加。关联数据限于当前页并尽量批量查询。固定小列表可一次加载。验证首屏、下一页、末页和代表性数据量。

- 新建 Git 分支统一使用 `YYMMDD-创建者-业务名` 格式。日期取分支创建当天，`llg` 创建校园认证分支的示例为 `261110-llg-campus-verification`。
- Git 提交信息使用中文。采用 Conventional Commits 时，保留类型前缀，提交标题的描述和正文使用中文。
- 先读目标文件、调用方、POM 和配置，再动手。非单行改动先给出涉及文件与验证计划。关键歧义通过弹框确认。
- 按入口、用例、领域、基础设施的顺序审视新功能。优先复用现有模型，只添加需求需要的能力。
- 在工作区根目录使用 `mvn verify` 验证。交付说明改动、实际验证结果与待办。禁止跳过或删除测试、关闭检查。未经明确授权禁止提交、强制推送或改写历史。
- 未经确认禁止安装依赖、改动依赖清单、删除数据、修改权限、发版上线或调用外部系统。构建及配置中禁止硬编码或披露口令、令牌、连接串和个人敏感信息。
- 部署阶段先确认目标和影响，再验证构建产物、服务状态、启动日志及健康检查。按需配置数据库、缓存与消息中间件。
