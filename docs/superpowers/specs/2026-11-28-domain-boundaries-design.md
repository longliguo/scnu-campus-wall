# 领域边界调整

本次执行用户已认可的领域审查建议，保持 HTTP 接口及业务限制，使用现有 Java 17、Spring Boot、MyBatis，不修改依赖、数据库字段或现有联调模拟范围，不提交 Git。

## 职责

- 帖子搜索由领域查询能力协调搜索 Port 和本地帖子 Repository；仓储不再调用远端。保留搜索顺序、失效命中补页、游标、10 批/3 秒预算。
- 帖子更新收窄为浏览及删除两个明确操作，避免承诺任意字段更新。并发浏览仍用行锁，删除权限仍由聚合判断。
- Domain 使用媒体标识；HTTP 入口转换媒体 URL、Bearer 协议。图片解码在 HTTP 入站适配完成，格式、尺寸和大小限制仍在领域判断。
- 资料领域通过媒体服务接口检查头像归属；资料实体维护昵称与身份规则，跨域资料查询使用 Case 批量组装，再由 Mapper 转换 DTO。
- 模型维护自身不变量，VO 复制集合。领域服务采用 I 接口与 impl，实现按能力划分，举报与反馈从互动中分离。
- 不引入没有变化需求的策略或责任链，不给只读投影增加生命周期行为。

## 调用示例

```mermaid
sequenceDiagram
  participant HTTP as HTTP入口
  participant Query as 帖子查询服务
  participant Search as 搜索Port
  participant Repo as 帖子仓储
  HTTP->>Query: 领域查询条件/游标
  Query->>Search: 查询命中
  Search-->>Query: 标识/排序位置
  Query->>Repo: 当前可见帖子批量查询
  Repo-->>Query: 领域帖子
  Query-->>HTTP: 保序分页结果
```

## 验证

回归现有 API、事务、搜索、Mapper 契约测试；补充直接领域调用的头像越权、模型非法输入、集合修改、搜索边界和批量作者测试。根目录执行 mvn verify；本机设置 JAVA_HOME 到已安装 JDK17，离线运行避免安装依赖。与基线比较告警。无前端源码或交互改动。
