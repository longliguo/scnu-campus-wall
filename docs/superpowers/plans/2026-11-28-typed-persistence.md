# 查询结果与 Lambda 显式类型修正计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use subagent-driven-development to implement this plan task-by-task.

**Goal:** 修复固定结构 DAO 查询使用 Map、Lambda 参数缺少显式类型的问题。

**Architecture:** DAO 返回具体 PO，MyBatis resultMap 显式映射，Repository 内转换为领域对象。业务字典和异构协议数据继续使用 Map。

**Tech Stack:** Java 17、MyBatis、JUnit 5、Mockito，沿用已有依赖。

**Spec:** 用户已确认的两个问题及本文件约束。

## Global Constraints

- 保留现有 SQL、排序、分页、事务及 HTTP 行为。
- 不改依赖清单、环境配置，不提交 Git；保留工作区既有修改。
- Java 生产与测试 Lambda 参数均使用显式准确类型。
- 固定结构 DAO 结果使用具体 PO 和显式 resultMap，业务字典及协议 Map 保留。
- 测试代码仅放 src/test；低频辅助工具放忽略的 log/。

## Review Focus

- JDBC 时间字段正确转换，空时间保持空值。
- bigint 计数与布尔查询字段类型正确。
- 收藏分页的时间、标识与普通帖子查询的可选列正确。
- 评论热度列与空查询结果保持原行为。
- Lambda 显式类型保留泛型且无行为变化。

### Task 1: DAO 查询结果类型化

**Files:** infrastructure 的 IPostDao、IInteractionDao、IProfileDao、IMediaDao、INotificationDao，相关 PO、Mysql*Repository；app 中对应 Mapper XML 与查询测试。

- [x] 读取接口、SQL、调用方，添加能检出 Map 输出缺陷的回归断言，运行确认失败。
- [x] 添加最少必要 PO 与显式 resultMap，迁移 Repository 和测试夹具。
- [x] 用实际 MyBatis 结果处理验证时间、计数、布尔值及可选列；运行相关测试。

### Task 2: Lambda 参数类型与最终复核

**Files:** Java 生产和测试源码中隐式 Lambda 参数声明；必要的映射回归测试。

- [x] 用编译器语法树定位隐式参数并解析准确类型。
- [x] 补齐类型，仅修改参数声明与必要导入。
- [x] 对照修改前 SQL 快照确认查询语义未变。
- [x] 根目录离线 clean verify；复核告警、git diff --check、约束并提供中文 commit 建议，不执行提交。
