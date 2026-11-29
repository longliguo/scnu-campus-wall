# Infrastructure 规范对齐设计

## 目标与范围

落实已采纳的 Infrastructure 审查建议：统一使用表 PO 和标量，移除无效通知适配器与通用标识协调组件，明确 ES 数据类型，集中客户端配置，限制评论回复加载规模。保持现有帖子、搜索、收藏、通知和媒体行为；评论回复改为按需分页。禁止提交 Git、安装依赖、修改依赖清单、删除业务数据、修改权限或调用外部服务。

## 持久化对象

表对象仍位于 dao/po，完整映射对应表的列，采用明确 Java 类型与 MyBatis resultMap。保留 Instant 等既有时间类型，不照搬技能示例中的 java.util.Date。

PostPO、CommentPO、MediaPO、NotificationPO、TaskPO、PostMediaPO 分别对应 post、post_comment、media_object、notification、task、post_media。ProfilePO 对应 campus_user，改用 CampusUserPO 明确表含义。实际读写需要的表对象完整建模；不为未使用的表补建 PO。

DAO 不定义查询结果对象或统计投影，也不返回 Map、领域类型或改名 DTO。查询返回完整表 PO 或标量（及其 List）。补充真实 post_category、post_favorite 表 PO 用于分类关联与收藏游标，不为未使用的表创建对象。

帖子、评论、通知、搜索文档先在数据库中筛选、稳定排序、分页，再批量查询当前页所需的用户、分类、媒体表 PO，由 Repository 组装。收藏先分页读取 PostFavoritePO，再批量读取对应帖子，按收藏顺序还原结果，游标使用收藏关系自身的时间和 ID。

统计保留在数据库。批量计数 DAO 返回按输入 ID 顺序排列的 List<Long>；SQL 用输入序号显式排序，重复 ID 保留对应计数，不存在的 ID 返回 0。当前用户点赞、收藏返回匹配的 ID 标量列表；评论点赞数和热度返回单个 Long。SQL 内部可以计算热度和排名，但不将计算列映射到 PO。

## 标识查询与通知

移除 CampusIds：用户标识查询由 IProfileDao 提供，媒体标识查询由 IMediaDao 提供；Repository 显式注入自身需要的 DAO。保留现有空头像转换及标识不存在时的语义，避免借此重写异常体系。

当前站内通知已经由 INotificationRepository 入库。移除空 LocalNotificationPort、无实际用途的 INotificationPort 以及 NotificationServiceImpl 中的 send 调用，同步调整装配与测试。不新增外部推送能力。

## ES 与技术配置

以明确的 ES 文档 DTO 和排序游标 DTO 替换跨方法传递的 Map<String, Object> 与 List<Object>。异构 JSON 结构只在 Elasticsearch 客户端内组装，保持 ES 字段、排序及 search_after 协议不变。

在 infrastructure/config 中创建 HTTP 客户端 Bean，两个 ES 客户端位于 infrastructure/elasticsearch，协议 DTO 位于 elasticsearch/dto；它们注入共享的 ES HttpClient，MinIO 注入独立客户端以保留其连接超时。请求级超时保持原值，不引入新配置项，不修改依赖。

MinIO 的 MediaObjectStorage、MinioObjectStorage 位于 infrastructure/minio，MinioMediaStoragePort 保留在 adapter/port；HTTP Bean 装配仍在 config。此次仅迁包和引用调整，保留现有上传、下载、签名及建桶行为。

## 评论回复分页

保持根评论分页。每个根评论首屏仅返回最早的 3 条回复，使用批量 SQL 按根评论分组取前 4 条，额外一条用于判断是否还有回复；不逐根评论查询，也不在 Java 中读取全部回复后截断。

新增按帖子及根评论读取回复的接口 GET /posts/{postId}/comments/{rootCommentId}/replies，使用 create_time、id 升序游标和有界页大小（默认 20，沿用项目分页上限）。校验根评论存在、属于当前帖子且是根评论。DTO 增加回复下一页游标及是否还有回复，保留已有 replies 字段。

前端帖子详情页为各根评论维护独立回复游标、加载状态及错误状态，显示“查看更多回复”，追加后按 ID 去重。发送回复后刷新对应评论线程，避免游标与本地新增项混排。涉及 Domain、Case、Trigger、API、Mapper 和前端的改动仅限该流程。

此处选择“有限预览加独立分页”，优于仅给全部回复加全局 LIMIT（会导致部分线程回复被截断且无法获取），也优于逐线程查询（增加首屏查询次数）。

## 验证与交付

先为分页边界、查询映射及通知持久化行为补充必要测试，观察预期失败，再实现。调整现有构造器和装配测试，确保测试替身只位于 src/test。

从项目根目录执行 mvn verify；前端执行 package.json 已有的检查命令，不安装依赖。使用已有无头浏览器能力打开帖子详情页，检查回复预览、下一页、末页、重复点击、错误重试及控制台错误。数据库测试只在已有明确的测试环境运行；外部服务调用另行说明影响并等待确认。若运行环境无法提供，明确记录未验证项，不以编译或 HTTP 200 替代渲染验证。

不修改数据库字段，因此无需数据库迁移。核对 PO 与已有初始化 SQL 一致。保留当前未跟踪的前端 .vite/ 文件，不清理用户工作区。
