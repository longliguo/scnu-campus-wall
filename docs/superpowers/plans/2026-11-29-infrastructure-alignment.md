# Infrastructure 对齐实施计划

> 执行技能：executing-plans。在当前会话实施，不提交 Git。

**目标：** 落实已确认的 Infrastructure 对齐设计。
**设计：** ../specs/2026-11-29-infrastructure-alignment-design.md
**技术：** Java 17、Spring Boot、MyBatis、Vue 3、TypeScript。
**约束：** 不安装依赖、不修改依赖清单、不修改数据库字段、不调用外部服务；保留原有未跟踪文件。

## 任务与验证

- [x] 1. 先补充 PO 与初始化表字段一致性测试，运行确认失败；将 dao/po 中读取投影迁移为 dao/XxxQueryResult，补全实际使用的表 PO 和显式映射，更新 DAO、Mapper、Repository 与现有映射测试。
- [x] 2. 调整 Repository 构造器及相关测试，显式注入所属标识 DAO，移除 CampusIds；移除空通知 Port、领域契约、调用及测试装配，保留通知入库行为。
- [x] 3. 将 ES 文档及排序游标改为准确类型；config 中装配独立的 ES 和 MinIO HttpClient，更新 Gateway 与本地 HTTP 夹具测试。
- [x] 4. 先补回复预览、稳定游标、末页和错误根评论测试；Domain 增加 replies 查询及校验，MyBatis 批量查询每根前四条并返回三条预览，新增有界回复分页接口与 DTO 游标；同步内存测试适配器。
- [x] 5. 前端帖子页按线程追加回复，保留通知定位、加载互斥、错误重试与去重；发送后刷新线程数据。运行类型检查、前端测试及小程序构建，使用现有无头能力验证页面。
- [x] 6. 根目录 mvn verify，核对无新增告警、无遗留类型引用、无多余改动；执行最终代码审查，交付实际结果与未验证项。

## 重点边界

相同时间回复按 ID 稳定排序；不同帖子和非根评论不能作为根查询；每个线程预览独立限量；刷新与旧请求竞态不覆盖新数据；通知跳转到未加载回复仍可定位。

## 执行记录

用户已明确要求实施；在现有业务分支执行。基线构建输出位于忽略目录 log/。设计中的独立查询类型直接放 dao 下，避免新建不符合技能目录的包。


## 验证结果

- 根目录 `mvn -o verify`：BUILD SUCCESS，108 tests，0 failures / errors / skipped。
- 前端 `npm run type-check`、`npm test`（5 项）、`npm run build:mp-weixin`：通过。
- Chrome 无头 H5 手机视口 390×844，模拟 API：三条预览、失败重试、追加去重、末页、收起展开、通知定位、排序竞态、根分页保留回复与点赞状态通过；运行时异常为 0。
- Mapper 通过 MyBatis XML 解析、参数契约和查询结果映射测试；7 个表 PO 与初始化 SQL 字段集合一致。
- `git diff --check` 通过；依赖清单无改动，未提交 Git，未调用真实数据库、ES 或 MinIO。
- 日志中的 JVM CDS 提示来自既有 Mockito 测试运行机制；未出现编译警告。真实 MySQL 查询执行与微信开发者工具渲染未验证。

执行偏差：PO 形状测试首次启动受默认 Java 路径拒绝访问影响，首次取得的测试结果已为绿色，未获得该项改前红灯证据；回复预览测试已取得明确红灯（expected 3, actual 6）后修复。HTTP 回环测试和前端服务在沙箱内受限，改为已获工具审批的本机离线测试执行。通知目标增加单线程查询接口以保留分页后深链接定位能力。

独立审查已执行，发现的线程刷新、定位代次、缓存覆盖及回复点赞缓存问题均已修正并在无头页面回归。保留当前业务分支与未提交改动，不执行合并、推送或工作区清理。


## 后续修订：DAO 仅 PO 与标量（本节取代原查询投影方案）

用户明确禁止 Result / QueryResult / 统计投影，已授权直接执行。

- [x] 增加返回类型约束测试，确认原 MediaQueryResult 返回值导致预期失败。
- [x] 移除所有 DAO 查询结果类，将表关联改为当前页批量 PO 读取及 Repository 组装，保留数据库分页；增加分类与收藏关系完整表 PO。
- [x] 统计返回有序标量列表及匹配 ID 列表，不加载全部明细，不逐条请求数据库。
- [x] 同步映射与批量组装测试，执行干净完整构建，核对产物中无旧结果类。
- [x] 回归相关页面，记录真实服务未联调的边界。


修订验证结果：`mvn -o clean verify` 成功，114 tests，0 failures/errors/skipped。DAO 返回类型约束、9 个 PO 的初始化表字段一致性、收藏顺序和游标、批量标量统计、当前页关联组装与 Mapper 映射测试通过。正式 JAR 内旧 QueryResult/BulkResultDTO 类为 0。头部的108测试记录为上一阶段结果，本轮以114为准。

Chrome 无头 H5 390×844、模拟 API 的三条预览、重试、去重、收起展开、通知定位、排序竞态、根页保留回复与点赞状态均通过，运行时异常0。未连接真实 MySQL/ES/MinIO；本轮无前端代码或接口契约变更。独立只读审查未发现确定缺陷。依赖清单无改动，未提交Git。项目 AGENTS.md 已记录 DAO 仅 PO/标量规则。


## 后续修订：Elasticsearch 独立中间件包

按用户确认，将两个 ES Gateway 迁移并更名为 elasticsearch/ElasticsearchPostClient、ElasticsearchPostSearchClient，六个协议 DTO 迁移至 elasticsearch/dto。ElasticsearchPostPort 保留领域转换，HTTP Bean 装配仍在 config。同步原有测试引用、项目约定和 ES 文档；未修改任务枚举或其他中间件实现。

验证：`mvn -o clean verify` 成功，114 tests、0 failures/errors/skipped；原搜索、Bulk 和组件扫描11项测试也通过。正式 JAR 中8个ES类均位于新包，旧gateway路径ES类为0。源码与文档无旧类名引用，`git diff --check`通过，无新增编译告警（保留既有Mockito JVM CDS提示）。未调用真实ES、未修改依赖、未提交Git。


## 后续修订：MinIO 独立中间件包

按用户确认，将 MediaObjectStorage、MinioObjectStorage 从 gateway 迁至 minio，MinioMediaStoragePort 改用新包接口。逐字核对两个存储类型除 package 声明外无内容变化；HTTP Bean 装配留在 config。同步项目约定及设计，不增加抽象、DTO或依赖。

验证：`mvn -o clean verify` 成功，114 tests、0 failures/errors/skipped。正式 JAR 中两个 MinIO 类型位于 minio，旧 gateway 路径类型为0；源码无旧包引用，`git diff --check`通过，无新增编译告警（仅既有Mockito JVM CDS提示）。未连接真实MinIO，未提交Git，保留原有工作区及暂存改动。
