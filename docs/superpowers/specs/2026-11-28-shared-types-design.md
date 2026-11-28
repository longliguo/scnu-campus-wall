# 公共类型与搜索同步任务归属

用户已批准撤除 domain.community 公共容器，并要求一起调整只有通用模型的 domain.task。本次保持 Java 17、现有依赖、表结构和 HTTP 行为，不提交 Git。

- 将 CommunityException 改为 types.exception.BusinessException，保留分类、异常消息及 HTTP 错误映射，不合并语义不同的既有 AppException。
- types.paging.PageVO 仅保存不可变结果、hasMore 和结构化下一页位置。分页计算移到 types.paging.Pagination。
- 将含 pinned 的游标改成业务无关的 PagePositionVO(priority, rank, time, id)，只表达降序稳定排序位置。帖子置顶/评论热度/收藏时间如何生成这些排序值仍由各自查询决定；公共类不引用领域。
- HTTP 的四段 ~ 游标格式与原校验保持不变，parse/encode 放到 trigger.http.mapper.PageCursorHttpMapper。领域及仓储仅传结构化位置，不编码协议字符串。
- domain.task.TaskEntity 改为 post.model.entity.PostSearchSyncTaskEntity(id, postId)，将通用 businessId 转换成帖子语义。通用表 task_type 枚举归入 infrastructure.dao.po.TaskTypeEnum，ITaskDao/TaskPO 保持通用持久化能力。
- 不修改 SQL 表字段、任务状态编码、任务确认/失败策略、搜索补页预算、客户端 nextCursor 格式。不调整无关媒体包组织。

验证分页排序与边界、原游标往返和非法输入、待同步任务转换；回归现有帖子/通知/评论/收藏的首屏下一页末页、搜索同步、Mapper 与全部 API 测试。根目录离线 clean verify，使用已安装 JDK17 和缓存测试代理；仅本机模拟服务。
