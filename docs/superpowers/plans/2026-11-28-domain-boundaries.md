# 领域边界调整 Implementation Plan

> 执行技能：subagent-driven-development。用户已要求依照审查建议执行；不重复请求相同范围授权。

**Goal:** 修复已确认的领域边界与模型职责问题，保持现有 HTTP 行为。
**Architecture:** 远端搜索通过领域服务协调；领域媒体标识与 HTTP URL 隔离；领域模型和服务保障规则，Case 编排跨域视图。
**Tech Stack:** Java 17 / Spring Boot 3.4.3 / MyBatis 3.0.4。
**Spec:** ../specs/2026-11-28-domain-boundaries-design.md

## Global Constraints

不改依赖、不改数据库字段、不提交、不覆盖工作区既存修改；Java 显式类型；测试不访问真实外部系统。

## Review Focus

失效搜索命中的补页上限；浏览并发计数；直接调用资料服务的头像越权；URL 与媒体标识往返；空页及系统作者批量查询。

### Task 1 搜索与帖子仓储
- [x] 搜索回归测试先迁移到领域查询服务，确认 RED。
- [x] 修改 IPostRepository、MysqlPostRepository、LocalPostRepository、PostService 及相关测试：仓储不持有 Port，增加可见帖子批量读取，view/remove 明确操作。
- [x] 保持搜索首屏、游标下一页、末页、失效命中及预算测试通过。

### Task 2 模型规则与不可变性
- [x] 新增模型测试，确认非法昵称、角色、帖子内容与可变列表的 RED。
- [x] 修改 PostAggregate、ProfileEntity、CommentEntity、CommentThreadVO、PageVO：创建/变更操作维护自身规则，复制集合。
- [x] 运行模型测试并复核恢复历史数据与新建规则的区别。

### Task 3 媒体、资料与入口
- [x] 新增直接领域头像越权和媒体探测边界测试，确认 RED。
- [x] MediaService 使用领域媒体标识与图片属性，ImageIO 实现移动到 HTTP 入站适配；HTTP 入口集中转换 Bearer/媒体 URL。
- [x] ProfileService 通过 IMediaService 校验归属；补充领域服务接口并移动实现。
- [x] 举报、反馈分离能力及仓储，迁移调用方。
- [x] 新增 Profile Repository/DAO/XML 的批量读取与帖子视图 Case；Mapper 仅映射已取得数据。

### Task 4 集成与交付
- [x] 检查全部调用方、遗留类名、领域禁止依赖和 Java 规约。
- [x] 根目录 mvn verify，复核测试和基线告警；独立审查后修复发现。
- [x] 交付文件、方法、验证结果及未验证项。

## 实际验证

- 使用已安装 JDK17，离线根目录 clean verify：85 项测试，0失败/错误/跳过。
- Windows 沙箱拒绝动态Attach和本机回环，命令使用已缓存ByteBuddy agent并在沙箱外运行本机模拟测试；没有改项目依赖或权限。
- 相比上一轮60项测试日志，无新增Maven/编译警告；保留既有JVM CDS提示；本次还输出2处负向启动测试的预期WARN，历史日志未记录这两处，不能声称运行时日志完全无新增。
- git diff --check通过；发布产物无五个旧具体Service类。
- 独立只读审查发现的null媒体400/500回归已修复并复审通过。
- 未连接真实MySQL/ES/MinIO，未改前端，不涉及渲染验证。

## 复验命令（PowerShell）

```powershell
Set-Location 'D:\Java\Project\scnu-campus-wall'
$env:JAVA_HOME = 'D:\Java\Develop\jdk17'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
$env:MAVEN_BASEDIR = (Get-Location).Path
mvn -o '-DargLine=-javaagent:D:/Java/Develop/apache-maven-3.8.8/mvn-repository/net/bytebuddy/byte-buddy-agent/1.15.11/byte-buddy-agent-1.15.11.jar' clean verify
```
