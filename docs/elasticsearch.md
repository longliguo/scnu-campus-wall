# 本地 Elasticsearch 与 Elasticvue

## 版本与兼容性

- Elasticsearch 使用官方镜像 `docker.elastic.co/elasticsearch/elasticsearch:8.19.26`，镜像自带 Java 运行环境。
- 项目使用 Java 17、Spring Boot 3.4.3，其 BOM 管理的 ES Java 客户端版本为 8.15.5。官方客户端支持连接同一大版本中更高的小版本服务端；后续增加客户端时仍须实际联调。
- Elasticvue 使用 `cars10/elasticvue:1.17.0`，用于查看索引、映射、文档和执行 REST 查询。
- Java 通过现有 HTTP/JSON 依赖写入 ES，未增加 Maven 依赖或中文分词插件。

## 启动与访问

在项目根目录的 `.env` 中设置 `CAMPUS_ES_PASSWORD`。首次初始化时该值用于设置 `elastic` 用户密码；已有数据目录时，修改环境变量不会自动修改用户密码。

在项目根目录执行：

```powershell
docker compose config --quiet
docker compose up -d --no-deps --wait --wait-timeout 180 elasticsearch
docker compose up -d --no-deps --wait --wait-timeout 60 elasticvue
docker compose ps elasticsearch elasticvue
```

- ES：`http://127.0.0.1:19200`。
- Elasticvue：`http://127.0.0.1:18080`。首次打开选择“添加集群”，名称填 `scnu-campus-wall`、地址填 `http://127.0.0.1:19200`，启用基本认证，用户名填 `elastic`，密码取自 `.env` 的 `CAMPUS_ES_PASSWORD`。
- 连接信息由界面保存在当前浏览器。Docker 预置集群不允许编辑认证信息，因此不预置集群，也不向网页静态配置注入密码。
- 两个端口仅绑定本机。ES 保留密码认证，开发环境使用 HTTP，CORS 仅允许本机 Elasticvue 的两个来源。
- ES 数据保存在 `docker-data/elasticsearch`，已被现有 `/docker-data/` 规则忽略。
- 节点传输层启用 TLS，首次启动自动生成本地 CA 及其签发的节点证书并保存在 `docker-data/elasticsearch-certs`，后续启动复用。HTTP 接口仍使用上述本机地址。
- ES 为单节点，JVM 堆 1 GB、容器内存上限 2 GB。这是本地启动配置，不代表已完成 500 万帖子容量评估。单节点索引有副本时，健康状态可能为 yellow。

停止服务并保留数据：

```powershell
docker compose stop elasticvue elasticsearch
```

## 验证

检查容器健康状态、无认证请求返回 401、认证后获取版本和集群健康，以及浏览器中 Elasticvue 的集群连接、索引列表、REST 查询和运行时错误。

排障日志统一保存在根目录 `log/` 下，不提交 Git。不要直接输出完整 Compose 配置或容器环境，以免显示密码。

### 本次验证结果（2026-11-27）

- Compose 配置检查及 `git diff --check` 通过；两个新增容器均 healthy，集群 green。
- 未认证返回 401；正确认证返回 ES 8.19.26；允许来源的 CORS 预检成功，非允许来源返回 403。
- 无头 Edge 158 实际添加集群并登录，版本展示、索引页和 REST `GET _cluster/health` 验证通过；重新加载后的页面与 REST 操作无运行时错误。
- Java 17 下离线 `mvn verify` 全量通过，13 项测试、0 失败、0 错误、0 跳过，构建无 WARNING。
- 启动时仍记录 OpenTelemetry API 使用告警，以及集群状态恢复期间的推理端点告警和保留用户认证错误；集群恢复后健康与认证验证通过。这些启动日志尚未消除，未通过关闭日志或检查进行隐藏。
- 容器日志与浏览器验证截图位于根目录 `log/elasticsearch/`。

## 帖子增量同步

- local 环境启动后，通过 `@Scheduled(fixedDelay = 3000)` 在每轮结束后三秒处理下一批，单实例、同步执行，每批最多 200 条。
- 发布和首次软删除在原 MySQL 事务内向通用 `task` 表新增一条 `task_type=post_search_sync` 的任务，帖子 ID 保存为 `business_id`。重复删除、浏览量、点赞、收藏、评论、资料修改不登记。
- 任务状态为 `0 待处理 / 1 成功 / 2 失败`。仅扫描待处理，不合并任务、不添加搜索版本字段、不自动重试失败任务。
- 批量读取当前帖子数据，包括软删除状态，通过 Bulk 完整覆盖 `campus-posts-search` 别名对应索引中相同帖子 ID 的文档。远端调用不持有数据库事务。
- 索引首次有待同步数据时创建，包含正文、分类、置顶信息、发布时间和删除状态；local 索引为单分片、零副本。失败原因使用固定短语，不保存原始 ES 响应。
- 每条任务分别确认结果；成功记录完成时间。应用中断时尚未确认的任务仍待处理，重启后可能再次执行。
- 只允许一个应用实例执行该定时任务。当前不支持多实例领取协调，失败数据不会自动追平。

已有数据库需先执行增量 SQL。如果数据库尚未执行任何同步任务迁移，先执行初始同步表 SQL，再执行通用任务升级 SQL；后者保留旧任务记录并改名，不修改帖子原表：

```powershell
$OutputEncoding = [System.Text.UTF8Encoding]::new($false)
Get-Content -Raw -Encoding UTF8 .\docs\database\migrations\2026-11-27-post-search-sync.sql | docker compose exec -T mysql sh -c 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD exec mysql --user=root --default-character-set=utf8mb4 scnu_campus_wall'
Get-Content -Raw -Encoding UTF8 .\docs\database\migrations\2026-11-27-generic-task.sql | docker compose exec -T mysql sh -c 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD exec mysql --user=root --default-character-set=utf8mb4 scnu_campus_wall'
```

空库的 `docs/database/mysql-schema.sql` 已直接包含通用 `task` 表，不再运行上述旧表迁移。已有旧同步表的数据库只执行第二条通用任务升级 SQL。应用使用 `.env` 中的 `CAMPUS_ES_PASSWORD`，可用 `CAMPUS_ES_ENDPOINT`、`CAMPUS_ES_USER` 指定地址和用户。完成建表后启动：

```powershell
java -jar .\scnu-campus-wall-app\target\scnu-campus-wall-app.jar --spring.profiles.active=local
```

当前代码的关键词查询已改为 ES，非关键词信息流和个人列表继续使用 MySQL。启用前必须先完成下述全量导入和别名设置；ES 不可用时返回 503，不回退到 MySQL 全文检索。任务清理与主动告警仍未实施。

### 增量同步验证（2026-11-27）

- Java 17 下 `mvn verify` 通过：23 项测试，0 失败、0 错误、0 跳过，无构建 WARNING。
- 获得确认后，已对本机业务库执行上述增量建表，不修改既有帖子。
- 新建隔离数据库启动真实应用，验证了业务和任务事务回滚、发布定时同步、浏览量不登记、首次删除同步、重复删除不登记，以及失败原因落库后不再扫描。
- 完整记录位于 `log/post-search-sync/integration-verification.json`；隔离测试库和少量验证样例保留，未执行数据清理。

参考：[Spring Boot 3.4.3 依赖](https://github.com/spring-projects/spring-boot/blob/v3.4.3/spring-boot-project/spring-boot-dependencies/build.gradle)、[ES Java 客户端兼容政策](https://www.elastic.co/docs/reference/elasticsearch/clients/java)、[Elasticvue 部署说明](https://github.com/cars10/elasticvue#docker)。

## 全量导入与检索切换

- 本次全量数据核实为 5,000,123 条。正文使用 ES 内置双字 ngram，保留原有至少两个字符的搜索要求；匹配采用短语过滤，避免前导通配符。
- 新索引按置顶、置顶顺序、纳秒时间和帖子 ID 排序；查询不统计精确总数。沿用前端现有游标，通过 search_after 深分页。
- ES 只返回当前批命中 ID 和排序值，MySQL 按当前页批量查询可见帖子与图片，保持 ES 顺序，补齐增量删除造成的空洞。补洞固定每批 `size+1` 条，最多十批，每轮继续前检查三秒循环预算；超过预算返回 503，不把未扫描完成的结果误报为末页。预算不取消已经发出的 ES/MySQL 调用。
- 全量入口使用固定主键上界，每批 1000 条，不使用大 OFFSET；每批全部写入成功才推进 `log/es-search-cutover/import-progress.json`，失败直接退出，可按检查点续跑。
- 导入阶段 `search-import` 不启动三秒增量定时任务；每次变化补齐从初始任务边界重读当前业务状态，不修改任务成功/失败状态。
- 运行命令（目标示例为新索引；执行前先确认运行容器挂载到预期磁盘）：

```powershell
java -Xms64m -Xmx512m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -jar .\scnu-campus-wall-app\target\scnu-campus-wall-app.jar --spring.profiles.active=local,search-import --spring.main.web-application-type=none --campus.elasticsearch.index=campus-posts-20261127 --logging.level.edu.scnu.campuswall.infrastructure.dao=INFO
java -Xms64m -Xmx512m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -jar .\scnu-campus-wall-app\target\scnu-campus-wall-app.jar --spring.profiles.active=local,search-import --spring.main.web-application-type=none --campus.elasticsearch.index=campus-posts-20261127 --search-import.phase=delta --logging.level.edu.scnu.campuswall.infrastructure.dao=INFO
```

全量完成后核对文档数，恢复刷新并验证热词、分类和分页，再将 `campus-posts-search` 别名指向新索引并启动新版本。旧索引保留。切换期间暂停业务写入，变化补齐和别名切换完成后再恢复单个后台消费者；如果业务不能暂停写入，需要另外设计不停写切换流程，不能直接照搬本次停写步骤。

### 本次全量与切换结果（2026-11-27）

- 已完成全量 5,000,123 条及增量补齐（本次边界后任务为 0）。MySQL 总数、可见数与 ES 文档数均为 5,000,123；各分类聚合数量也一致。
- 当前索引为 `campus-posts-20261127`，读写别名为 `campus-posts-search`，`is_write_index=true`；刷新恢复为 `1s`，事务日志保持 `request` 持久化。旧 `campus-posts` 索引保留。
- 本机项目现位于 `D:/Java/Project/scnu-campus-wall`。移动后旧容器保留 C 盘绝对挂载的问题，已通过备份现有数据、重新创建容器修复；MySQL、ES、Redis、MinIO 挂载源均为 D 盘项目目录。ES 数据目录为 `docker-data/elasticsearch`。
- 原来的 Windows 共享目录 NIO 读取使 Lucene 排序刷盘阻塞。隔离 3 万条数据对比：`hybridfs` 刷新约 8.4 秒，`mmapfs` 约 2.1 秒。本次导入索引单独设置 `index.store.type=mmapfs` 后完成续导，未改全局默认。该低层设置不作为其他部署环境的默认推荐，参见 [ES 存储说明](https://www.elastic.co/docs/reference/elasticsearch/index-settings/store)。
- 导入断点通过临时文件原子替换保存。Windows 下导入进行时不要打开、读取或监视 `import-progress.json`；本次连 Node 读取也遇到过文件占用。监控进度读取导入输出日志，导入退出后再核对断点文件。未确认批次重放仍使用相同 ES 文档 ID。
- 新版本后端已在本机 8080 端口启动，local 模式启用三秒增量调度。实际关键词请求使 ES 搜索统计增加，SQL 只回查命中帖子和相关页面数据；不再执行 MySQL MATCH。
- API 已验证首屏 20 条、下一页无重复、分类筛选、无命中、深游标分页、末页 2 条；当前页正文、分类、作者和时间与 ES 一致，浏览量不进入 ES。
- “测试”查询在并行首次启动/数据核验期间，API 首次约 4.1 秒、随后约 0.55–0.70 秒；核验结束后独立连续五次获取 20 条，耗时 145/100/113/96/113 毫秒。这是本机预热后的样本，不代表冷启动或并发负载承诺。
- Java 17 `mvn verify`：30 项测试通过，0 失败、0 错误、0 跳过，无 Maven WARNING；Mockito 的既有 JVM CDS 提示仍存在。新增补洞回归先复现旧代码失败，修正后通过，独立代码复核已关闭发现项。
- 通用任务表已完成保留数据迁移。迁移库与从初始化 SQL 新建的隔离库，列名、类型、字符集、默认值及索引一致。真实隔离联调通过事务回滚、发布三秒同步、浏览不登记、首次软删、其他任务类型不消费，以及失败记录短原因且不再重试。
- 无头 Chrome（430×932）实际打开 H5 搜索页，验证输入“测试”后渲染 20 张卡片、加载更多追加到 40 张、无结果状态，接口均为 200、下一页携带游标；无运行时异常和网络失败。未运行微信开发者工具。
- 结果分别保存在 `log/es-search-cutover/` 下的 `index-verification.json`、`source-verification.json`、`api-verification.json`、`latency-verification.json`、`task-integration-verification.json`、`browser-verification.json` 与 `final-verify.log`。备份、旧索引、隔离测试库和验证索引保留，没有删除数据。

### 代码位置与本轮未做项

- `MysqlPostRepository.list/searchPage`：关键词转 ES、当前页批量回查、稳定游标和有界补洞；`insert/update` 同事务登记通用任务。
- `ElasticsearchPostSearchGateway.search`：ES 条件过滤与 `search_after`；`ElasticsearchPostGateway.bulk`：固定 ID 批量覆盖、逐项结果和精简错误，写入请求超时 60 秒。
- `PostSearchImportJob.run`、`PostSearchImportServiceImpl`、`PostSearchMapper.xml`：主键顺序扫描、批次确认、检查点与变化补齐。
- `TaskMapper.xml`、`ITaskDao`、`TaskPO`、`domain/task`：独立通用任务类型与持久化；`PostSearchSyncJob.syncPendingTasks` 保持 `fixedDelay=3000`。
- `docs/database/mysql-schema.sql` 与 `docs/database/migrations/2026-11-27-generic-task.sql`：初始化与保留数据的表/字段改名迁移。
- 本轮未增加依赖、未实现任务清理或主动告警、未提交 Git。失败任务不会自动追平，仍按已确认方案保留供排查。
