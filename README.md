# 南海华师校园墙

面向南海华师校园的交流社区，包含微信小程序、Web 管理后台和 Java 后端，支持分享校园生活、交换闲置、发布求助及互动交流。

目前处于开发联调阶段。用户可用预置测试身份体验发帖、互动和实时私信。正式微信登录尚未接入，校园认证和订阅通知仅供联调演示。校园墙助手默认关闭，需由管理员[配置并启用服务](docs/development.md#校园墙助手)。

## 页面预览

用户端底栏依次为「校园」「发现」「＋」「消息」「我的」。点「＋」选择分类发帖，在「消息」查看互动通知、私信和置顶的校园墙助手。更多操作见[功能与页面布局](function.md)。

以下截图来自本机浏览器，使用模拟接口和虚构数据。移动端为 uni-app H5 预览，微信小程序的显示效果以实际设备为准。

| 校园首页 | 帖子详情 |
| :---: | :---: |
| ![校园首页：分类与帖子流](docs/images/campus.png) | ![帖子详情与评论](docs/images/post-detail.png) |
| **发现与搜索** | **发布帖子** |
| ![发现与热门帖子](docs/images/discover.png) | ![发布帖子表单](docs/images/publish.png) |
| **消息中心** | **校园墙助手** |
| ![互动通知、置顶助手与私信列表](docs/images/messages.png) | ![请校园墙助手帮忙撰写约球帖](docs/images/assistant.png) |

### 管理后台

管理后台支持折叠导航、多页签切换和窄屏布局，列表保留页码分页。内容审核在桌面端并排展示队列与详情，窄屏下使用抽屉查看；分类管理提供发布权限筛选和微信端预览。详细操作见[管理端开发说明](docs/development.md#管理端)。

![管理端登录](docs/images/admin-login.png)
![内容审核](docs/images/admin-audits.png)
![帖子管理](docs/images/admin-posts.png)
![分类管理与微信端发布预览](docs/images/admin-categories.png)

## 主要功能

- **浏览与发布**　分类浏览、校园热榜、搜索历史和关键词高亮、图文发帖、评论回复、点赞收藏、举报与反馈。
- **消息与私信**　从帖子详情私信作者，在消息中心查看会话、收到的点赞和评论。底栏角标实时汇总未读消息，零条时隐藏，最多显示 99。
- **校园墙助手**　支持流式回答，每位用户保留最近 20 轮完整问答。提问时会将最近 5 轮上下文发送给已配置的服务，请勿发送个人敏感信息。
- **个人中心**　编辑昵称与头像，查看发布记录、审核进度、互动和收藏，切换测试身份。
- **管理后台**　审核内容、处理举报和反馈、管理帖子、评论、用户与分类，配置自动审核和校园墙助手。
- **内容审核**　异步审核投稿，结合本地规则、历史结论、百炼模型、阿里云内容审核与人工处理。第三方服务未配置时转人工审核。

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

在“我的 → 编辑资料 → 更换头像”中可选 9 款猫头像，也可从相册选择不超过 5 MB 的 PNG、JPEG 或 GIF。点击“使用此头像”可预览，点击“保存”后提交审核。审核通过前仍显示原头像。

若默认端口被占用：后端可追加 `--server.port=8081`；管理端启动前设置 `$env:CAMPUS_ADMIN_API_TARGET='http://127.0.0.1:8081'`，H5 启动前设置 `$env:CAMPUS_WALL_BACKEND='http://127.0.0.1:8081'`。前端端口以启动终端输出为准。

第三方自动审核需要额外配置及服务调用授权，基础启动不要求提供密钥；配置与审核机制见 [开发说明](docs/development.md)。`local` 配置和联调登录不应直接用于生产。

## 许可证与反馈

根 `pom.xml` 声明 Apache License 2.0，仓库目前尚未附独立 `LICENSE` 文件。问题与建议可通过仓库 Issues 反馈。
