# 环境组件一致性 Implementation Plan

**Goal:** 正式代码不使用 Profile 切换实现，本地与生产只区分参数。
**Architecture:** 正式组件无条件装配，测试通过 src/test 的配置替换出站适配器，共用正式业务实现。
**Spec:** ../specs/2026-11-28-profile-consistency-design.md

## Global Constraints

保留工作区原有修改；不改依赖、数据库字段或敏感配置；不提交；测试只使用本机模拟。

## Review Focus

local/prod 真实组件集合相同；测试类不进入正式产物；测试不扫描真实适配器；搜索分页路径沿用正式服务；缺少必要配置仍应启动失败。

### Task 1 实测装配差异
- [x] 新增 BeanAssemblyTest，确认 prod 缺真实适配器的 RED。

### Task 2 移除环境分支并隔离替身
- [x] 移除正式组件的 Profile；将8个内存适配器移入测试并去掉组件注解。
- [x] 用测试内存搜索Port配合正式PostQueryServiceImpl，移除Domain中测试查询实现和关键词仓储接口。
- [x] 增加测试专用配置和应用，迁移API/装配/分页测试；普通配置文件只区分参数。

### Task 3 验证
- [x] 运行装配测试及全部回归；独立审查。
- [x] 先clean清除旧产物，再根目录verify，检查产物不含测试替身、正式源码无Profile，无新增告警类别。

## 实际验证

- BeanAssemblyTest 两项 RED 已实测：prod 缺少真实适配器与搜索工作流，组件集合不一致。
- 迁移后先 clean test 清除旧类；首次针对性回归发现 ApplicationContextRunner 未加载 Boot 的测试类型排除 initializer，测试配置误扫导致重复通知Port。没有放宽原断言，改由正式 SpringApplicationBuilder 启动验证缺少数据库配置。
- 最终根目录离线 verify 成功：93 项测试全部通过，0失败/错误/跳过；local/prod 组件注册集合一致，关键真实组件齐全。
- 主源码及产物无 Profile 注解；Infrastructure 产物不含8个内存适配器，Domain产物不含测试查询实现/接口，App产物不含测试配置。
- git diff --check通过；Maven/编译告警0，JVM CDS和两处预期负向启动WARN与上轮相同。
- 独立只读复审确认修正；未改依赖、表字段或连接配置，未实际连接生产依赖，未提交Git。

复验（PowerShell，需要本机回环测试权限）：

```powershell
Set-Location 'D:\Java\Project\scnu-campus-wall'
$env:JAVA_HOME = 'D:\Java\Develop\jdk17'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
$env:MAVEN_BASEDIR = (Get-Location).Path
mvn -o '-DargLine=-javaagent:D:/Java/Develop/apache-maven-3.8.8/mvn-repository/net/bytebuddy/byte-buddy-agent/1.15.11/byte-buddy-agent-1.15.11.jar' clean verify
```
