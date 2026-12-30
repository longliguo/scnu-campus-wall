# 本地开发与内容审核说明

本文保留原 README 中的配置、迁移及审核细节。快速启动和页面预览见 [README](../README.md)。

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

登录后默认打开「举报处理」，带页面地址片段的链接会直达对应页面。左侧菜单可折叠，打开过的页面可从顶部页签切换，宽度不足时点「+数量」查看其余页签。

「内容审核」在桌面端并排显示队列和详情。点击队列文字切换记录，点击左侧图标展开全文，窄屏下点记录即可展开。自动审核开关在右上角的「自动审核配置」中。「分类管理」按发布权限筛选列表，微信端预览始终展示全部允许发布的分类。

提供登录退出、帖子评论查询与删除、举报处理、用户封禁解封。已有数据库先备份并人工执行 `docs/database/migrations/2026-11-30-admin-mvp.sql`；空库使用完整初始化 SQL，不重复执行迁移。

管理写接口严格校验 JSON 类型：布尔字段使用 `true`／`false`，整数排序字段不能使用字符串或小数，不自动将数字／布尔值转换为文字。人工审核原因最多 200 字。用户被封禁后，仍可批准其封禁前已提交的帖子（含旧版待审稿件）；评论、资料沿用账号状态校验。较新的资料申请获批后，旧申请不能再批准覆盖新资料。分类与审核开关配置采用最后一次保存生效。

分类管理支持列表、新增、修改名称、排序及用户发布资格，分类代码创建后不可修改。用户端浏览、分类筛选和帖子展示使用数据库配置；发布选择器仅展示允许用户发布的分类，服务端同步校验。分类删除沿用逻辑删除及已有的内容检查。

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

分类及管理员表调整：已执行上述迁移的数据库，备份后人工执行 `docs/database/migrations/2026-12-02-dynamic-category-admin-user.sql`，移除 `post_category.is_enabled` 并将 `admin_account` 重命名为 `admin_user`。原启停状态不再保留，`is_publishable`、删除状态及管理员记录保持不变；迁移后须使用配套的新版本应用。空库使用完整初始化 SQL。


### 内容审核

帖子提交在同一事务中保存正式帖子与审核快照，立即返回待审核结果，不执行内容判定。评论与昵称头像修改也先保存待审核快照，由后台处理，人工通过后才写入正式内容。三个提交接口返回 `{ id, status, reason, resourceId }`：`id` 是审核记录 ID；帖子提交时即返回 `resourceId`（帖子 ID）。仅通过审核的帖子进入公共列表、搜索、详情和互动；资料审核期间原资料保持不变。

帖子、评论和资料审核直接扫描 `content_audit`，不登记通用任务表，不在提交后立即触发。每轮结束后间隔 3 秒扫描，最多处理 20 条，领取后逐条判定，不在判定期间持有数据库事务。状态为 `WAITING`（待审核）、`PROCESSING`（审核中）、`PENDING`（待人工审核）、`APPROVED`（已通过）、`REJECTED`（未通过）、`ERROR`（审核异常）。失败后间隔 60 秒重试，最多执行 3 次；领取有效期 5 分钟，超时任务限量恢复，旧领取令牌不能覆盖新结果。执行异常不会判为内容违规；异常达到上限后供管理员查看，当前不提供手动重试入口。存量 `PENDING` 仍表示待人工审核。

审核链保留在 Domain，固定顺序为 **本地规则 → 历史结论 → 千问图文审核 → 阿里云通用安全审核 → 人工审核**。本地明确违规直接拒绝；有效历史最终结论直接复用。千问检查正文及全部图片，`PASS` 直接通过、`BLOCK` 直接拒绝、`REVIEW` 继续阿里云。阿里云正文及全部图片 `Pass` 才通过，`Block` 拒绝，`Review` 转人工；风险等级沿用 `none → Pass`、`low/medium → Review`、`high → Block`。服务未配置、超时、响应无效或图片超出送审限制时转人工，所有节点跳过或没有最终结论也转人工。帖子、评论和资料均支持自动通过；评论和资料由 Case 在同一事务中写入正式业务表并记录获批资源，写入失败时回滚审核结果，领取过期或重复完成不会重复发布。帖子通过沿用审核状态控制公开可见性，并登记搜索同步任务，不重复创建帖子。

千问使用百炼兼容接口、非思考模式及严格 JSON Schema，仅返回 PASS／REVIEW／BLOCK，不采用模型自报的置信度。联合检查正文、图片及图片文字，覆盖通用内容安全风险、校园诈骗、商业引流、人身攻击及隐私曝光，正常二手交易、社团招新、合理批评和本人联系方式不因出现相关词语直接拒绝。千问图片通过 Base64 Data URI 传入，逐张校验归属；本项目送审预算为单图最多 10 MiB、全部图片最多 20 MiB，不截断图片列表，超限转人工。阿里云使用标准文本服务（正文、评论为 `comment_detection_pro`，昵称为 `nickname_detection_pro`）及图片 `baselineCheck`。图片通过 `DescribeUploadToken` 获取官方临时空间上传后送审，不开放本地私有图片地址。标准文本超过600字、图片超过20MB时转人工，不截断内容；这部分不会调用对应付费检测。模型输出视为不可信输入；技术异常及原始响应不作为公开拒绝原因。

本地开发直接在项目根目录 `.env` 中填写审核配置（已列好配置项），启动工作目录使用项目根目录，修改后重启后端；无需另配 IDEA 环境变量。对应映射位于 `application.yml` 的 `campus.audit`：千问需要 `QWEN_AUDIT_API_KEY`、`QWEN_AUDIT_MODEL`（选择同时支持多图视觉输入、严格 JSON Schema 和非思考模式的具体型号；不支持时接口失败转人工）；`QWEN_AUDIT_ENDPOINT` 默认指向百炼国内兼容接口，使用其他国内地域时须配置匹配该地域的 HTTPS 完整 Chat Completions 地址和密钥。阿里云需要 `ALIYUN_AUDIT_ACCESS_KEY_ID`、`ALIYUN_AUDIT_ACCESS_KEY_SECRET`，`ALIYUN_AUDIT_REGION` 默认 `cn-shanghai`。本地凭据从 `.env` 加载，也支持进程环境变量覆盖；生产环境通过环境变量注入。未配置不发起对应远程请求，审核转人工。千问请求超时 20 秒、阿里云单次请求超时 10 秒；服务故障直接转人工，不重复产生付费请求，后台任务自身异常仍按队列重试策略处理。首次真实调用会向对应服务发送正文或图片并可能计费，须先确认服务配置和调用授权。

结论必须匹配场景、完整提交指纹和审核策略版本；指纹包括正文、实际图片字节摘要及分类、联系方式、回复目标等参数，换图不能复用旧结论。前后端均检查上传限制，后端另外解码核验图片。发布间隔为 10 秒，同一用户 60 秒内不能重复提交相同内容；该限制依赖事务内的用户行锁，支持多实例。

后台“内容审核”页提供阿里内容审核和百炼模型审核两个独立开关，保存于 `system_config`，配置键为 `audit.aliyun.enabled` 和 `audit.bailian.enabled`，值为 `true` / `false`。新环境默认关闭，关闭跳过该节点；开启但缺少服务配置或调用失败时转人工。每次开始审核读取一次配置快照，保存后新审核立即采用新值，执行中的审核不变。只允许管理员读取和修改，写入沿用会话和CSRF校验，后台只显示配置状态，不返回密钥。存量库须先执行 `docs/database/migrations/2026-12-04-audit-settings.sql`，再人工执行 `docs/database/migrations/2026-12-05-system-config.sql`（保留旧表和开关值，重复执行不覆盖新配置）；完整初始化SQL已同步，不在应用启动时自动修改数据库。

官方入口：[开通按量审核](https://common-buy.aliyun.com/?commodityCode=lvwang_cip_public_cn)、[购买增强版资源包](https://common-buy.aliyun.com/?commodityCode=lvwang_cipbag_dp_cn)。外部协议依据：[百炼结构化输出](https://help.aliyun.com/zh/model-studio/qwen-structured-output)、[阿里文本审核](https://help.aliyun.com/zh/document_detail/2684669.html)、[图片审核](https://help.aliyun.com/zh/document_detail/467829.html)、[原生HTTPS调用](https://help.aliyun.com/zh/document_detail/433945.html)。

规则存于 MySQL 的 `audit_prohibited_phrase` 和 `audit_advertising_template`，启动加载并在每天北京时间 04:00（Asia/Shanghai）刷新内存快照，加载失败保留上一份快照。词组使用 Trie 匹配，广告模板要求全部片段出现；拒绝规则额外检测去除空白、标点和不可见格式字符后的文本。本地规则不支持拼音、谐音及完整繁简转换，语义判断交由千问节点；具体识别效果须以校园样本评测为准。原两个 TXT 文件已移除。

`content_audit.source` 独立记录当前判定来源：`PROHIBITED_PHRASE:违禁词表`、`ADVERTISING_TEMPLATE:广告模板`、`HISTORY:历史结论`、`BAILIAN:百炼模型`、`ALIYUN:阿里云内容服务`、`MANUAL:人工`。审核列表接口增加 `source`；未命中自动规则或历史来源未知时为 `null`，进入人工队列不代表已由人工判定，人工最终处理后更新为 `MANUAL`。该字段记录当前结论来源，不保存完整节点执行轨迹或具体命中词条。现有快照、重试、去重与版本字段仍有实际用途，保留。已有数据库在运行新版前执行 `docs/database/migrations/2026-12-04-audit-source.sql`，空库初始化 SQL 已同步。

`audit_conclusion` 只存高成本审核的最终结论，当前由人工审核写入，拒绝可直接复用，通过可直接批准帖子、评论和资料；自动规则、复用命中、待定和异常不写入。没有有效人工结论时，直接复用 `content_audit` 中同场景、完整指纹及规则版本一致、30 天内由阿里云或百炼自动通过的记录；`HISTORY` 记录不作为自动通过来源，避免持续复用延长有效期。有效人工拒绝优先于自动通过。相同场景、指纹及策略版本通过唯一键维护一条结论，人工结论默认有效 30 天，可通过 `is_enabled` 停用，同键写入可纠正。`AuditServiceImpl.POLICY_VERSION` 表示高成本审核标准，改变该标准时递增；当前版本为 3（完整图文审核及帖子自动通过），新提交不复用版本 1、2 的结论；既有审核记录不自动重审；升级前已进入 PENDING 的评论和资料仍通过管理端人工处理，不能只改状态代替发布。一般词库更新无需递增，当前拒绝规则始终先执行。不回填结论表；符合上述条件的现有自动通过流水也可直接复用，旧版本或来源未知的流水不参与。

词库导入 SQL、来源摘要及许可位于 `docs/database/moderation/`。`approved-phrases.json` 是逐条语义判断、复核后确认的明确拒绝词表；62,375 个候选经语义审阅保留 4,066 条，再按连续子串匹配语义删除包含已有短词组的 1,063 条长词组，最终保留 3,003 条（原短词组及其来源不变，匹配覆盖不变），全部命中即拒绝，词组及模板表不再保存 `action` 字段；疑似词、普通名称、历史域名及未能确定的内容不导入，也不附带疑似广告模板。分类包括辱骂、露骨色情、违禁交易、赌博推广和非法服务等，不能将候选总量视为拦截规则数量。生成器不使用正则或关键词模式决定收录，仅校验明确词表、重复及词组间包含关系约束并输出 SQL；manifest 的 excluded_count 仍仅指原语义审阅排除数，包含关系去重单独记为 containment_removed_count。重建命令：`python scnu-campus-wall-app/src/test/resources/moderation/build_seed.py`，不联网、不连接数据库、不需要原始归档。更新词库时须先审阅并修改明确词表，再生成 SQL；重复导入保留数据库已有规则及停用状态，不自动覆盖或清理旧记录。

阿里云审核保留风险标签编码，按服务端固定映射生成中文拒绝原因，例如 `pt_to_sites` 显示“疑似站外引流”、`pt_to_contact` 显示“疑似广告引流”。重复类别合并，最多展示三个类别；标签缺失或未知时显示“内容不符合发布规范”。不向用户展示服务名称、英文标签、置信分、命中原文或远端说明。用户端仅拒绝状态展示原因，待审和异常状态使用统一提示；已有记录无法还原标签，不自动回填。

管理端“内容审核”提供待审分页、全文图片查看及通过/拒绝，拒绝必须填写原因；用户在“我发布的”单一列表查看上述六种状态的帖子，卡片左下角仅显示状态图标，点击后由底部弹层展示状态及未通过原因，不提供编辑重提，分类及点赞评论数量保持显示。“我发布的”使用 `GET /api/v1/me/post-records?page=1&size=20`，返回 `{ items: [{ post, status, reason }], hasMore, nextCursor }`，数据库统一筛选排序分页；`post` 沿用帖子展示结构，已通过审核记录不会重复展示。管理接口为 `GET /api/admin/v1/audits/pages`、`POST /api/admin/v1/audits/{id}/decision`（`{ approved, reason }`）；已移除独立“我的审核”页面、入口与用户审核列表接口；帖子审核结果统一在“我发布的”查看，待审投稿跳转该列表，资料待审返回个人中心提示。待审图片仅本人凭认证或管理员会话可读，已公开内容引用的图片可公开读取。

“我发布的”删除兼容旧版未创建正式帖子的审核稿件：校验作者后软删除审核稿件，保留快照，停止展示、领取和审核写回；正式帖子仍走原删除流程。已有数据库运行新版前需执行 `docs/database/migrations/2026-12-05-own-post-draft-delete.sql` 增加删除标记；空库初始化已包含该字段，无需执行这条增量迁移。本次不自动修改数据库。

已有数据库需备份并经确认后执行 `docs/database/migrations/2026-12-02-content-audit.sql`（尚未执行时）及 `docs/database/migrations/2026-12-03-audit-policy.sql`，再执行 `docs/database/migrations/2026-12-04-async-post-audit.sql`，空库用完整初始化 SQL，再导入 `docs/database/moderation/seed.sql`。旧迁移产生的通过样本不再参与新结论复用；存量正式内容保持公开。本次不自动执行数据库迁移或导入，运行新版前必须先准备新表。

管理页面无头浏览器测试：在管理端目录运行 `node test/audit.browser.mjs`（先启动开发服务，使用本地模拟接口）。

## 消息未读计数

底栏的消息角标合计未读点赞通知、评论通知和私信条数。没有未读时隐藏，超过 99 条时显示 `99`，服务端保留真实总数。

WebSocket `/ws/chat` 在认证成功或重连后推送 `INBOX_COUNTS` 完整快照，包含 `like`、`comment` 和 `chat`。点赞、取消点赞、评论、私信及已读状态变化在事务提交后触发更新。前端直接应用快照，不轮询计数，也不因收到快照再发 HTTP 请求。`GET /api/v1/chats/unread-count` 按登录身份统计全部会话，返回 `{ "count": 0 }` 形式的结果，不接受客户端用户标识。

## 校园墙助手

单节点部署。默认首次保存时自动生成数据目录下的 assistant.key，重启后复用，无需手动配置。密钥与密文同目录，能读整个目录的人可解密数据。需要分开保管时，从首次启动起使用环境变量 `CAMPUS_ASSISTANT_MASTER_KEY`（32 字节安全随机数据的标准 Base64 编码，由密钥管理系统持久提供）。主密钥与服务 API Key 独立，切勿提交到仓库。配置与每位用户最近 20 轮问答使用 AES-GCM 加密，默认写入运行用户主目录下的 `.campus-wall/assistant`，可通过 `campus.assistant.directory` 指定持久卷。仅允许服务账号访问，备份时分别保管数据和主密钥。丢失或直接替换主密钥将无法读取已有数据。不要让多个实例并发写入此目录。

助手默认关闭。管理员在「校园墙助手」填写 campus-wall-agent 的完整接口地址和该服务签发的 API Key，保存后下次请求生效。地址须以 `/v1/chat/completions` 结尾，不能含用户信息、查询参数或片段。仅当校园墙后端启用 `local` 且未启用 `prod` 时允许 HTTP，例如 `http://127.0.0.1:8090/v1/chat/completions`。其他环境必须使用 HTTPS。

保留原地址时可留空 API Key 以沿用已保存的密钥，更换地址必须重新填写。点击「测试连接」会读取欢迎语并向已保存的服务发送一条固定问题，可能计费。更换服务后，用户后续提问会把此前最近 5 轮问答一并发送到新服务。

模型与欢迎语由 agents 配置。欢迎语使用 agents 的 `campus.assistant.welcome`（环境变量 `CAMPUS_ASSISTANT_WELCOME`），修改后重启 agents。校园墙不保存或发送模型名称。小程序分块显示生成中的回答。上游明确报告截断、返回空回答或缺失结束标记时，后端不保存该轮，前端撤回临时回答并保留问题供重试。

上游使用 Bearer 鉴权和 Chat Completions 的 `messages`、`stream=true`，不传 `model`，读取 SSE `choices[0].delta.content`，收到 `[DONE]` 后保存。欢迎语读取相同服务前缀下的 `GET /openapi/v1/assistant`，携带同一 Bearer 密钥及 `X-Campus-User: campus-wall`，不调用模型；agents 不可用时返回加载失败，不使用本地欢迎语兜底。旧配置文件继续可读，原模型和欢迎语字段忽略，已有聊天记录保留。问题最多 2000 字符，回答最多 16000 字符。反向代理需关闭流式响应缓冲。用户端 `GET /api/v1/assistant` 获取会话，`preview=true` 仅返回最后一轮，`POST /api/v1/assistant` 提交 `question`，返回 SSE，事件数据为 `text:`、`failure:` 加表单编码文本或 `done:`。管理端 `GET/PUT /api/admin/v1/assistant` 仅使用 `enabled`、`endpoint`、`apiKey` 保存配置，响应不返回密钥，`POST /api/admin/v1/assistant/test` 测试已保存的服务。

从仓库根目录运行本地模拟页面测试（需要 Chrome 和已安装的前端依赖）：

```powershell
Set-Location scnu-campus-wall-frontend-admin
npm run build
Set-Location ../scnu-campus-wall-frontend-weixin
node node_modules/@dcloudio/vite-plugin-uni/bin/uni.js build -p h5
node test/assistant.browser.mjs
```
