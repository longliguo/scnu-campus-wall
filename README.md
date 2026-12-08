# 南海华师校园墙

面向南海华师校园的交流社区，包含微信小程序、Web 管理后台和 Java 后端，支持分享校园生活、交换闲置、发布求助及互动交流。

目前处于开发联调阶段，用户登录使用预置测试身份，尚未接入正式微信登录；校园认证、订阅通知为联调演示，私信暂未开放。

## 页面预览

以下为当前代码连接本机开发数据库的真实截图，包含虚构演示数据。移动端截图来自 uni-app H5 联调预览，不代表微信真机效果。

| 校园首页 | 帖子详情 |
| :---: | :---: |
| ![校园首页：分类与帖子流](docs/images/campus.png) | ![帖子详情与评论](docs/images/post-detail.png) |
| **发现与搜索** | **发布帖子** |
| ![发现与热门帖子](docs/images/discover.png) | ![发布帖子表单](docs/images/publish.png) |

管理后台：内容审核与帖子管理。

![内容审核](docs/images/admin-audits.png)
![帖子管理](docs/images/admin-posts.png)

## 主要功能

- **用户端**：分类浏览、热榜与搜索、图文发帖、评论回复、点赞收藏、互动消息、举报反馈、个人资料与发布记录。
- **管理端**：内容审核、举报处理、帖子与评论管理、用户封禁解封、分类管理、反馈处理和自动审核开关。
- **内容审核**：异步审核投稿，结合本地规则、历史结论、百炼模型、阿里云内容审核与人工处理；第三方服务未配置时转人工审核。

## 技术栈与目录

| 部分 | 技术 |
| --- | --- |
| 后端 | Java 17、Spring Boot 3.5.16、Spring Security、MyBatis |
| 用户端 | uni-app、Vue 3、TypeScript，目标为微信小程序 |
| 管理端 | Vue 3、TypeScript、Vite、Element Plus |
| 存储与搜索 | MySQL 8、MinIO、Elasticsearch 8 |

```text
scnu-campus-wall-app/              启动入口、配置与 MyBatis XML
scnu-campus-wall-trigger/          HTTP 等入站适配器
scnu-campus-wall-api/              对外 DTO 与契约
scnu-campus-wall-case/             用例编排与事务
scnu-campus-wall-domain/           领域模型、规则和出站接口
scnu-campus-wall-infrastructure/   数据库、搜索与对象存储适配器
scnu-campus-wall-types/            公共类型
scnu-campus-wall-frontend-weixin/  微信小程序
scnu-campus-wall-frontend-admin/   管理后台
docs/database/                    初始化、迁移与审核词库 SQL
```

开发约定见 [AGENTS.md](AGENTS.md)。

## 快速启动

需要 Java 17、Maven、Node.js 22.12+、Docker Compose；小程序预览另需微信开发者工具。以下 PowerShell 命令从项目根目录执行，前后端分别占用一个终端。

### 1. 本地环境

在根目录创建 `.env`，填写自己的本机配置；已有文件保留其他配置项，不要覆盖。值使用 Java properties 语法，不加引号或 `export`，反斜杠需要转义。

```dotenv
CAMPUS_DB_PASSWORD=替换为本机数据库密码
CAMPUS_REDIS_PASSWORD=替换为本机Redis密码
CAMPUS_ES_PASSWORD=替换为本机Elasticsearch密码
CAMPUS_MINIO_USER=替换为本机MinIO用户名
CAMPUS_MINIO_PASSWORD=替换为本机MinIO密码
```

```powershell
docker compose up -d
docker compose ps
```

等待 MySQL、Redis、Elasticsearch 健康检查通过。Compose 端口与 `application-local.yml` 对应；Redis 是配套服务，当前后端未接入。

首次使用空数据目录时，MySQL 自动执行 `docs/database/mysql-schema.sql`，创建表、分类及测试身份。已有库不会重新初始化，应先备份，再按现有版本核对 [迁移说明](docs/development.md)。不要向已有库重复执行完整初始化 SQL，也不要删除数据目录来重新初始化。

### 2. 后端

```powershell
mvn verify
java -jar scnu-campus-wall-app/target/scnu-campus-wall-app.jar
```

默认启用 `local`，从当前工作目录加载 `.env`，监听 `http://127.0.0.1:8080`。在另一个终端检查分类接口：

```powershell
Invoke-RestMethod http://127.0.0.1:8080/api/v1/categories
```

### 3. 管理后台

```powershell
npm --prefix scnu-campus-wall-frontend-admin ci --ignore-scripts
npm --prefix scnu-campus-wall-frontend-admin run dev
```

打开 `http://127.0.0.1:5174`，代理连接本机 8080 后端。使用维护者配置的管理员账号登录；**空库不会创建管理员账号**，需先在 `admin_user` 中配置用户名与 BCrypt 密码摘要，不提供默认密码。

### 4. 用户端

```powershell
npm --prefix scnu-campus-wall-frontend-weixin ci --ignore-scripts
npm --prefix scnu-campus-wall-frontend-weixin run build:mp-weixin
```

在微信开发者工具中导入 `scnu-campus-wall-frontend-weixin/dist/build/mp-weixin/`。当前使用游客 AppID；需要正式小程序能力时，在 `src/manifest.json` 中配置自己的 AppID 后重新构建。本机联调关闭合法域名校验，后端默认地址为 `http://127.0.0.1:8080`，仅适用于本机模拟器；真机需配置可达的服务地址。

也可以在浏览器预览当前界面：

```powershell
cd scnu-campus-wall-frontend-weixin
node node_modules/@dcloudio/vite-plugin-uni/bin/uni.js -p h5 --host 127.0.0.1 --port 5185
```

打开 `http://127.0.0.1:5185`，在“我的”中点击“登录”，选择“南海同学 A”或“南海同学 B”（对应 `student-a`、`student-b`）。此 H5 入口用于本地联调，正式目标仍为微信小程序。

若默认端口被占用：后端可追加 `--server.port=8081`；管理端启动前设置 `$env:CAMPUS_ADMIN_API_TARGET='http://127.0.0.1:8081'`，H5 启动前设置 `$env:CAMPUS_WALL_BACKEND='http://127.0.0.1:8081'`。前端端口以启动终端输出为准。

第三方自动审核需要额外配置及服务调用授权，基础启动不要求提供密钥；配置与审核机制见 [开发说明](docs/development.md)。`local` 配置和联调登录不应直接用于生产。

## 许可证与反馈

根 `pom.xml` 声明 Apache License 2.0，仓库目前尚未附独立 `LICENSE` 文件。问题与建议可通过仓库 Issues 反馈。

### 消息未读计数

底部消息角标为未读点赞通知、评论通知与私聊消息条数之和，0 时隐藏，最多显示 `99`，后台保留真实总数。复用现有 `/ws/chat` WebSocket，认证成功与重连后推送 `INBOX_COUNTS` 完整快照（`like`、`comment`、`chat`），点赞、取消点赞、评论及已读变化在事务提交后推送。前端直接应用计数，不轮询计数，也不因计数推送再发 HTTP 查询。`GET /api/v1/chats/unread-count` 使用当前登录身份统计全部会话，返回 `{ "count": 0 }`，不接受客户端用户标识。
