# 南海华师校园墙

## 项目简介

南海华师校园墙后端，提供帖子、评论、互动及用户资料等能力。

## 技术栈

Java 17、Spring Boot 3.5.16、Spring Security、MyBatis、MySQL、Elasticsearch、MinIO；管理端使用 Vue 3、TypeScript 和 Vite。

## 目录结构

各 Maven 模块按 app、trigger、api、case、domain、infrastructure、types 划分；数据库脚本位于 `docs/database/`，管理页面位于 `scnu-campus-wall-frontend-admin/`，独立工具位于 `tools/`。

## 开发规范

遵循 `AGENTS.md`；后端变更在根目录运行 `mvn verify`。

## 如何运行

准备 Java 17、Maven 和本机中间件，在项目根目录的 `.env` 中设置以下键：

```dotenv
CAMPUS_DB_PASSWORD=替换为本机数据库密码
CAMPUS_ES_PASSWORD=替换为本机Elasticsearch密码
CAMPUS_MINIO_USER=替换为本机MinIO用户名
CAMPUS_MINIO_PASSWORD=替换为本机MinIO密码
```

应用与 Compose 共用以上变量；已有的 Redis 密码和镜像变量供 Compose 使用，保留即可。`.env` 已被 Git 忽略。local 配置通过 `spring.config.import` 按 Java properties 语法加载它，值不要加引号或使用 `export`；反斜杠须转义。缺少文件时允许继续加载，但所需占位符必须由进程环境变量等配置源提供。

在项目根目录执行：

```powershell
mvn verify
java -jar scnu-campus-wall-app/target/scnu-campus-wall-app.jar
```

IDE 启动 `edu.scnu.campuswall.Application` 时，将工作目录设为项目根目录。默认启用 local 配置；`.env` 不应放入资源目录或打包进 JAR。

### 管理端

提供登录退出、帖子评论查询与删除、举报处理、用户封禁解封。已有数据库先备份并人工执行 `docs/database/migrations/2026-11-30-admin-mvp.sql`；空库使用完整初始化 SQL，不重复执行迁移。

完成 `mvn verify` 后，在交互式 PowerShell 中运行以下命令，按提示连接已迁移的目标库并创建初始管理员。工具隐藏口令输入，不写出密码或摘要：

```powershell
.\tools\create-admin.ps1
```

管理端需要 Node.js 22.12+（本次验证使用 Node.js 24），在项目根目录运行：

```powershell
npm --prefix scnu-campus-wall-frontend-admin ci --ignore-scripts
npm --prefix scnu-campus-wall-frontend-admin run dev
```

浏览器访问 `http://127.0.0.1:5174`，开发代理默认连接本机 8080 后端。构建执行 `npm --prefix scnu-campus-wall-frontend-admin run build`，产物位于该目录的 `dist/`。

管理接口前缀为 `/api/admin/v1`，由 Spring Security 过滤器链鉴权；独立管理员账号使用 BCrypt，管理会话保存在内存，连续 8 小时无操作或服务重启后失效。退出销毁会话；运维直接修改管理员凭据后需重启单实例以清除旧会话。连续五次登录失败后，同一来源冷却十五分钟。

生产部署让页面与 `/api` 同源，通过 HTTPS 访问，使用生产配置且保留 Secure、HttpOnly、SameSite=Lax Cookie 和 CSRF 防护。`local` 配置仅为本机 HTTP 调试关闭 Secure；不能直接作为生产配置。

### 管理端验证

在 `mvn verify` 通过且管理端依赖安装后，停止占用 5174、8091 的服务，执行：

```powershell
.\tools\test-admin.ps1
```

该工具需要 PowerShell 7 和本机 Chrome，使用无头模式验证页面与真实测试接口，涵盖分页、删帖删评论、举报处理、封禁解封和退出；仅使用测试类路径中的虚构数据，不连接真实数据库。截图与验证日志保存在 `log/`。未安装 Playwright。
