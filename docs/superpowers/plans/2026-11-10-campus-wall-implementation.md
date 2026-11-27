# 南海华师校园墙联调版实施计划

> 按任务执行并记录验证。采用串行执行时使用 executing-plans，采用分工执行时使用 subagent-driven-development。遵守 AGENTS.md 的依赖和 Git 约束。

**目标**是用两个测试账号走通分类浏览、图文发帖、互动、消息、个人中心和模拟认证。

**架构**是 uni-app 微信小程序通过 REST 调用现有 Java DDD 应用。领域定义规则及端口，基础设施在本地开发配置中提供内存适配器，微信通知使用开发替身。

**技术栈**为 Java 17、现有 Spring Boot 与 Maven 模块，以及 uni-app、Vue 3、TypeScript、Vite。

**设计**见 [联调版设计](../specs/2026-11-10-campus-wall-design.md)。

## 全局约束

- 在 `261110-llg-campus-wall` 开发。项目代码包使用 `edu.scnu.campuswall`。遵守现有模块依赖，不在 Trigger 中实现业务规则。
- 本地内存数据和模拟身份均仅用于联调。默认只监听本机。真实微信、证件采集、外部校园服务、支付和广告不纳入本轮。
- 后端沿用现有 POM。新建前端依赖清单和安装 npm 依赖须得到明确授权。禁止跳过测试。

## A. 后端社区接口

### A1. 本地会话与个人资料

- [ ] 在 app 测试目录增加 `SessionProfileApiTest.java`，先验证不存在的会话返回 401、测试身份彼此独立、更新只影响本人、关闭开发配置后测试登录入口不可用。
- [ ] 用 Maven 跑对应测试，记录 RED。
- [ ] 在 domain 的 `profile` 子域实现 Profile、认证状态与会话出站接口，在 infrastructure 的 `adapter/repository` 实现开发内存存储，在 app 配置开发绑定。
- [ ] 在 api/dto 和 trigger/http 增加 `POST /api/v1/dev/sessions`、`GET/PATCH /api/v1/me`、`POST /api/v1/me/verification`。业务接口通过 Bearer 测试会话识别身份。模拟提交只接受开发样例，返回模拟完成状态。
- [ ] 回跑测试并验证未启用开发配置时拒绝使用测试身份。

### A2. 帖子、图片、发现

- [ ] 增加 `PostApiTest.java`。覆盖空正文、无效分类、分页上限、图片类型与大小、分类和关键词匹配、热榜与置顶、本人发布查询。
- [ ] 跑测试观察 RED。实现 domain/post 领域模型和仓储接口，api/dto 输入输出，infrastructure 内存适配器及 trigger/http 控制器。
- [ ] 提供 `GET /api/v1/categories`、`GET/POST /api/v1/posts`、`GET /api/v1/posts/{id}`、`GET /api/v1/posts/hot`、`GET /api/v1/me/posts`、`POST/GET /api/v1/media`，媒体读取使用单个媒体 ID。
- [ ] 校验图片引用归属及可选联系方式，列表返回数据和是否还有下一页，详情打开后可观察浏览量。重新执行测试。

### A3. 互动和消息

- [ ] 增加 `InteractionApiTest.java`，测试跨帖回复拒绝、重复点赞或收藏无副作用、取消点赞、回复顺序、通知仅接收人可见、自我互动不产生通知、重复举报不重复登记。
- [ ] 跑测试观察 RED。新增 domain 下的评论、互动、消息模型及端口。用 case 层串联互动和站内消息写入，infrastructure 提供内存适配器和通知替身。
- [ ] 提供 `GET/POST /api/v1/posts/{id}/comments`、`PUT /api/v1/posts/{id}/like`、`PUT /api/v1/posts/{id}/favorite`、`POST /api/v1/reports`、`GET /api/v1/me/favorites`、`GET /api/v1/me/notifications`、`POST /api/v1/feedback`。
- [ ] 回跑 A1–A3 并执行完整 Maven 验证。通过后固定响应字段供前端使用。

## B. 微信小程序

### B1. 工程与公共层

- [ ] 取得依赖授权后，在 `scnu-campus-wall-frontend-weixin/` 用官方 Vue 3 / Vite / TypeScript 模板建立工程。将微信目标构建产物和 npm 安装目录加入忽略规则。
- [ ] 添加 `src/pages.json`、`src/manifest.json` 和 `src/api/`。请求层处理基地址、测试会话、接口错误与图片上传。前端单元测试覆盖失效会话、上传失败和列表分页。
- [ ] 用 `npm run type-check` 与 `npm run build:mp-weixin` 检查工程配置。

### B2. 页面与交互

- [ ] 实现 `src/pages/` 下校园、发现、详情、发布、消息、我的、资料设置、模拟认证。通过共享组件复用帖子卡片、空态和底部导航。
- [ ] 验证分类返回保留、热榜和搜索结果打开详情、重复点击发布、图片错误可重试、消息跳回原帖、切换账号后旧用户状态清空。
- [ ] 完成联调辅助页面、微信分享入口、五项服务未配置提示。用页面空态和错误状态区分没有数据与请求失败。
- [ ] 再运行 TypeScript 检查和微信小程序目标构建。

## C. 全链路验收

- [ ] 启动本地开发后端，测试账号 A 发图文帖，账号 B 搜索并点赞、回复、收藏，回到账号 A 确认消息和原帖关联。验证举报、资料编辑及模拟认证。
- [ ] 确认 `mvn verify`、前端类型检查、微信目标构建和 `git diff --check` 的结果。记录可用工具下的开发者工具验证结果。
- [ ] 记录联调命令、数据重启清空限制以及开发替身切换点。

## 本地联调命令

使用 Java 17、Maven 和 Node.js 24。先在项目根目录构建并启动服务。

```powershell
mvn.cmd -B verify
java -jar .\scnu-campus-wall-app\target\scnu-campus-wall-app.jar --spring.profiles.active=local
```

另开一个 PowerShell，在项目根目录执行：

```powershell
Set-Location .\scnu-campus-wall-frontend-weixin
npm.cmd ci
npm.cmd test
npm.cmd run type-check
npm.cmd run build:mp-weixin
```

在微信开发者工具导入 `scnu-campus-wall-frontend-weixin/dist/build/mp-weixin`，使用测试号模式运行。该构建用于桌面模拟器连接 `http://127.0.0.1:8080`。可以在「我的」切换南海同学 A 和 B。用 A 发帖，再用 B 搜索帖子并点赞、评论和收藏，切回 A 查看收到的消息。

重启服务会清空联调数据和旧会话。旧会话过期时可在「我的」重新选择身份。

## 验证记录

- 后端离线 Maven 全量验证通过，5 个测试通过。实际启动本机端口，通过 HTTP 验证双账号的帖子、回复、互动、通知、图片、资料与模拟认证。
- 前端 3 个协议测试通过，Vue TypeScript 检查通过，微信目标构建通过并核对 10 个生成页面。
- 开发机内存不足时，可用较小的 JVM 堆重跑测试。

```powershell
$env:MAVEN_OPTS = '-Xms16m -Xmx192m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -Dfile.encoding=UTF-8'
mvn.cmd -o -B --no-transfer-progress '-DargLine=-Xms16m -Xmx160m -XX:+UseSerialGC -XX:ActiveProcessorCount=2' verify
```

- 微信开发者工具中的界面走查尚未执行。npm 首次安装提示 uni-app 依赖树中有废弃包，前端类型检查和微信目标构建未因此失败。
