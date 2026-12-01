# 南海华师校园墙

## 项目简介

南海华师校园墙后端，提供帖子、评论、互动及用户资料等能力。

## 技术栈

Java 17、Spring Boot 3.5.16、Spring Security、MyBatis、MySQL、Elasticsearch、MinIO；管理端使用 Vue 3、TypeScript、Vite 和 Element Plus，列表每页 20 条，支持数字页码与直接跳页；确认操作使用组件弹窗，成功提示 3 秒后自动消失。采用灰白底与靛蓝主题，内容及举报详情通过侧边抽屉查看。

## 目录结构

各 Maven 模块按 app、trigger、api、case、domain、infrastructure、types 划分；数据库脚本位于 `docs/database/`，管理页面位于 `scnu-campus-wall-frontend-admin/`。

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

分类管理支持列表、新增、修改名称、排序及启停，分类代码创建后不可修改，不提供删除。分类配置目前仅在管理端维护，用户端仍沿用固定分类，尚未接入这些变更。

反馈管理支持按待处理／已处理筛选、页码分页、查看详情和填写处理备注，记录处理管理员，时间直接使用表的修改时间，不单独保存处理时间；不允许重复处理覆盖结果，不向用户发送回复通知。

已有数据库还需备份并人工执行 `docs/database/migrations/2026-12-01-admin-category-feedback.sql`，新增分类启停字段及反馈状态、处理管理员和备注字段，不新增反馈索引；空库继续使用完整初始化 SQL。

管理端需要 Node.js 22.12+（本次验证使用 Node.js 24），在项目根目录运行：

```powershell
npm --prefix scnu-campus-wall-frontend-admin ci --ignore-scripts
npm --prefix scnu-campus-wall-frontend-admin run dev
```

Element Plus 固定为 `2.13.0`，Vue 保持 `3.5.46`。`tsconfig.json` 显式加载依赖引用的 Web 标准和 Vue JSX 类型，并将 Element Plus 声明中的旧图标路径映射到官方图标包；`src/components.d.ts` 与入口注册同步；`src/element-plus-compat.d.ts` 使用 Vue 官方 HTML 类型补齐该版本虚拟表格引用的 JSX `class` 属性。保留严格的脚本及模板检查，不启用 `skipLibCheck`。

浏览器访问 `http://127.0.0.1:5174`，开发代理默认连接本机 8080 后端。构建执行 `npm --prefix scnu-campus-wall-frontend-admin run build`，产物位于该目录的 `dist/`。

管理接口前缀为 `/api/admin/v1`，由 Spring Security 过滤器链鉴权；独立管理员账号使用 BCrypt，管理会话保存在内存，连续 8 小时无操作或服务重启后失效。退出销毁会话；运维直接修改管理员凭据后需重启单实例以清除旧会话。连续五次登录失败后，同一来源冷却十五分钟。

生产部署让页面与 `/api` 同源，通过 HTTPS 访问，使用生产配置且保留 Secure、HttpOnly、SameSite=Lax Cookie 和 CSRF 防护。`local` 配置仅为本机 HTTP 调试关闭 Secure；不能直接作为生产配置。

管理端页码查询：`GET /api/admin/v1/{posts|comments|users|reports|feedback}/pages?page=1&size=20`，保留各列表原有筛选参数，响应为 `{ items, total }`；页码至少为 1，每页最多 100 条。原游标接口保持兼容。
