# 公共类型与任务归属 Implementation Plan

**Goal:** 撤除公共类型伪领域与通用任务伪领域，保持接口与数据行为。
**Architecture:** types 提供无业务依赖的分页/异常；Trigger 编解码游标；帖子域拥有搜索同步任务视图，Infrastructure 隔离通用任务表。
**Tech Stack:** Java17 / 现有 Spring Boot、MyBatis、JUnit。
**Spec:** ../specs/2026-11-28-shared-types-design.md

## Global Constraints

保留已有工作区修改，不改依赖、字段、状态、外部接口，不提交；显式 Java 类型。

## Review Focus

微秒时间和多重排序保留；nextCursor 仍为 HTTP 字符串；空页无游标；非法游标400；通用任务 businessId 不泄入帖子领域。

### Task 1 公共类型和分页
- [x] 先添加新分页/HTTP游标测试并确认编译 RED。
- [x] 迁移 BusinessException、PageVO；分离 Pagination、PagePositionVO、PageCursorHttpMapper。
- [x] 迁移全部 Java 调用方及 Mapper XML 的 cursor 属性引用；不改列名和查询算法。
- [x] 回归分页、API和Mapper测试。

### Task 2 帖子同步任务
- [x] 先迁移同步测试到 PostSearchSyncTaskEntity，确认 RED。
- [x] 将任务模型收回post、表类型枚举移至持久化；保持DAO与SQL行为，增加转换测试。
- [x] 回归同步、任务登记和Mapper测试。

### Task 3 复核与交付
- [x] 检查旧包引用、公共模块反向依赖、协议编解码位置和打包产物。
- [x] 独立只读审查与修复。
- [x] 根目录 clean verify，比较告警，记录结果与未验证项。

## 实际验证

- 新类型缺失的编译 RED 已确认；相关分页、游标、同步、Mapper 测试 34 项通过。
- 最终根目录离线 clean verify：91 项测试全部通过，0 失败/错误/跳过。
- Maven/编译告警为 0；JVM CDS 提示和两条负向启动测试 WARN 与上一轮相同，无新增告警类别。
- 独立只读审查通过；git diff --check 通过；领域产物无 community/task 包，共享类型实际进入 types 产物。
- 未修改依赖或数据库字段，未连接真实 MySQL/ES/MinIO，未改前端或提交 Git。

复验（PowerShell，测试需要本机回环连接）：

```powershell
Set-Location 'D:\Java\Project\scnu-campus-wall'
$env:JAVA_HOME = 'D:\Java\Develop\jdk17'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
$env:MAVEN_BASEDIR = (Get-Location).Path
mvn -o '-DargLine=-javaagent:D:/Java/Develop/apache-maven-3.8.8/mvn-repository/net/bytebuddy/byte-buddy-agent/1.15.11/byte-buddy-agent-1.15.11.jar' clean verify
```
