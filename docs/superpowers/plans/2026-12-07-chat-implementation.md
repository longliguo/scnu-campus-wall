# 一对一实时聊天实施方案

日期：2026-12-07。状态：代码已实施，验证记录见第 11 节；不自动提交 Git。

## 1. 目标与边界

将微信前端消息页、聊天页的内存演示数据替换为真实的一对一文字聊天。支持创建会话、会话分页、历史分页、发送重试、实时推送、未读数、已读回执和重连补拉。有效用户可直接联系其他有效用户，禁止自己联系自己；不增加好友关系、群聊、附件、撤回、删除或音视频。

采用单实例 Spring Boot + Spring WebSocket + MyBatis + MySQL。用户已授权新增 WebSocket starter。生产使用 HTTPS/WSS；本方案不执行部署，不修改在线数据库，不安装其他依赖。多实例路由不在本次范围，上线扩容前必须增加跨实例投递。

现有认证为数据库会话和预置测试身份，复用 ISessionService，不新增 JWT。当前工作区包含用户未提交的前端页面改动，必须保留。

## 2. box-im 源码依据

已只读访问作者 GitHub 仓库 master，未运行参考项目；Gitee HEAD 可访问，但尚未证明两个镜像提交相同。

- `PrivateMessageController`：HTTP 发送、离线拉取、历史查询、已读接口。
- `PrivateMessageServiceImpl.sendMessage`：校验好友关系、保存消息、调用 IMClient 推送。
- `saveMessage/getNextSeqNo`：会话锁及会话内递增序号。
- `loadOfflineMessage/loadHistoryMessage`：数据库恢复消息，限制时间和数量。
- `LoginProcessor`：长连接登录认证、绑定用户及终端、Redis 在线路由。
- `HeartbeatProcessor`：心跳响应及在线状态续期。
- `IMSender`：根据在线路由写入目标服务的 Redis List，支持本人其他终端同步。

源码入口：https://github.com/bluexsx/box-im 。上述类分别位于 im-platform、im-server、im-client 模块。

借鉴业务与推送分离、持久化恢复、会话序号和已读位置。当前不照搬 Netty 独立服务及 Redis 路由，避免引入本次不需要的部署组件。不能复制令牌和正文日志；已读更新必须限制本次上报序号上界。WebSocket 写成功仅表示交给连接，不作为用户已读证明。

## 3. 分层与文件职责

| 模块/位置 | 新增或调整 |
| --- | --- |
| api/dto/user/ChatDTO.java | 创建、发送、已读请求及消息、会话、分页响应；容器仅组织 DTO |
| trigger/http/user/ChatController.java | `/api/v1/chats` 的认证、格式校验和转换 |
| trigger/websocket/chat | WebSocket 配置、入口、会话管理；不访问 DAO |
| cases/chat/IChatCase.java、impl/ChatCaseImpl.java | 用户资料协作、事务、提交后推送 |
| domain/chat | 会话聚合、消息实体、分页值对象、服务、仓储与推送端口 |
| infrastructure/adapter/repository/MysqlChatRepository.java | PO 转换、受限批量读取和持久化适配 |
| infrastructure/dao/IChatDao.java、dao/po | 表 PO 和标量查询，禁止统计投影或 Map 返回 |
| app/resources/mybatis/mapper/ChatMapper.xml | 全部聊天 SQL，绑定参数 |
| app 配置和 trigger/pom.xml | WebSocket 装配、starter 依赖、连接限制 |
| docs/database/mysql-schema.sql、migrations/2026-12-07-chat.sql | 同步完整建表与增量建表 |
| frontend-weixin/src/api/chat.ts、composables/useChats.ts | 接口、共享会话状态、连接生命周期 |
| pages/messages/index.vue、pages/chat/index.vue | 真实分页和状态反馈，沿用既有外观 |

Domain 判断成员资格、消息内容及已读范围；Case 通过 Profile 公共服务校验用户状态，不跨域访问仓储。推送端口位于 Domain，连接发送适配与 WebSocket 技术实现就近装配，禁止依赖环。类型使用明确 Java 类型，不使用 var。

## 4. 数据模型

统一 utf8mb4，主键 id、create_time、update_time；不使用外键、CHECK 或级联。用户标识使用现有内部用户 ID，协议沿用现有公开用户标识并由适配器转换。

### chat_conversation

字段：id、first_user_id、second_user_id、last_seq（初始 0）、create_time、update_time。用户按稳定标识顺序排列，唯一索引 `uk_chat_participants(first_user_id, second_user_id)`。聚合维护二人关系及序号分配。

### chat_member

字段：id、conversation_id、user_id、last_read_seq（初始 0）、last_message_id（可空）、last_message_time（非空，新会话取创建时间）、create_time、update_time。

唯一索引 `uk_chat_member(conversation_id,user_id)`；列表索引 `idx_chat_member_page(user_id,last_message_time,conversation_id)`。摘要更新时间只在产生新消息时变化，读操作不改变列表顺序。未读数由当前页会话中序号超过 last_read_seq 且发送人不是本人的消息计算，数据库执行，避免逐会话查询。

### chat_message

字段：id、conversation_id、seq_no、sender_id、client_message_id、content（最大 500 字）、create_time、update_time。

唯一索引 `uk_chat_message_seq(conversation_id,seq_no)` 与 `uk_chat_message_retry(sender_id,client_message_id)`；历史查询使用会话序号索引。客户端编号为 UUID，重复编号正文或目标不一致返回冲突，不静默复用。

## 5. HTTP 契约

所有接口使用现有 Bearer 认证和统一异常映射。ID、序号在前端涉及大整数时以字符串传输，不依赖 JS number 精度。

| 方法及路径（前缀 /api/v1） | 入参 | 结果 |
| --- | --- | --- |
| POST /chats | peerId | 已存在或新建会话，双向并发创建收敛为同一会话 |
| GET /chats | cursor、size（默认20，上限50） | items、hasMore、nextCursor；对方资料、最新消息、未读数 |
| GET /chats/{id}/messages | beforeSeq 或 afterSeq、size（默认30，上限100） | items、hasMore、nextCursor；两个方向互斥 |
| POST /chats/{id}/messages | clientMessageId、content | 已持久化消息；重复请求返回同一结果 |
| PUT /chats/{id}/read | throughSeq | 单调推进后的本人已读位置 |

历史默认取最新一页，返回按序号升序展示；beforeSeq 向前查旧消息，afterSeq 升序查新消息。会话列表按最后消息时间和会话 ID 稳定倒序，游标包含两者；新建未发送会话明确返回但不伪造聊天消息。游标严格解析，尺寸和方向非法返回 400。非成员不能读、写或标记已读。

## 6. WebSocket 协议与生命周期

路径 `/ws/chat`，JSON envelope：`type`、`requestId`（请求关联，可空）、`data`。命令：AUTH、PING；事件：AUTH_OK、PONG、MESSAGE、READ、ERROR。

1. 建连后 10 秒内发送 AUTH，data.token 为现有会话令牌；令牌不得放 URL 或日志。认证前拒绝其他操作。
2. AUTH_OK 后绑定服务端解析出的用户；不信任客户端 userId。客户端每 25 秒心跳，75 秒无有效活动关闭。每次认证/心跳验证凭据与账号状态，使过期或封禁连接退出；实际参数在实现与文档中保持一致。
3. 同一用户多个连接均可接收同步；单用户连接数设上限，关闭及异常时清理，应用退出停止定时任务。
4. 入站文本帧上限 8 KiB，拒绝未知命令、二次认证和非法 JSON。单连接写入串行，限制发送缓冲与超时，慢连接关闭后通过数据库恢复。
5. 消息和已读事件仅向会话二人推送；推送失败记录安全元数据，不能使已提交 HTTP 操作失败。不得输出消息正文、令牌或个人敏感信息。

## 7. 事务、一致性与恢复

发送：认证 → 校验输入和双方状态 → 开启事务 → 锁会话行 → 校验成员 → 检查重复编号 → 分配 seq → 插入消息 → 更新两人成员摘要 → 提交 → 推送双方在线连接。

同会话行锁保证序号提交顺序，事务失败不推送。重试唯一冲突必须在可用事务边界外重新查询或采用明确的无异常冲突写入方式，避免在已回滚事务内继续操作。

已读：校验 throughSeq 对应当前会话且不超过已存在最新序号；用单调更新推进 last_read_seq。不能用无上界批量更新覆盖尚未展示的新消息。提交后同步已读事件。

恢复：先建立并认证连接，缓冲实时事件；刷新分页会话，当前会话按本地连续序号 afterSeq 分批补齐，再合并缓冲并按消息 ID 去重。检测序号缺口继续查询，不把收到的最大序号直接当连续位置。其余会话进入时再补历史。应用回到前台重新核实连接；退出登录销毁连接及用户状态，防止串号。

## 8. 前端交互

替换演示 composable，保留用户现有样式与改动。消息页展示加载、空列表、失败重试，触底追加。聊天页默认滚动到底部、向上加载旧消息并保留滚动位置；发送中阻止重复点击，失败保留正文与 clientMessageId，重试沿用编号。HTTP 和推送先后到达均能合并。

只在页面可见且消息实际展示后提交已读。后台到达消息只更新未读，不自动标记已读。断线显示连接状态，以有上限的指数退避重连；认证失败停止重连并走现有登录提示。

## 9. 分步实施与验收

- [x] 1. 阅读目标调用链、POM、配置与测试框架，建立基线；不覆盖用户未提交改动。
- [ ] 2.（主要实现和真实临时表测试已通过，共享表多连接并发验证待补） 先写领域/持久化测试并观察失败，再实现表、Mapper、仓储与领域；验证并发创建、同会话排序、去重、失败回滚、历史边界。
- [x] 3. 先写 HTTP 测试再实现 Case/Controller；覆盖未登录、封禁、跨用户、自己私聊、空白、500/501 字、非法游标、分页首末页和已读上界。
- [ ] 4.（连接实现、认证及实际收发测试已通过，超时/慢连接长时间验证待补） 先写真实 WebSocket 集成测试再实现连接；覆盖认证超时、错误令牌、过期、双用户推送、多连接、断线补拉、慢连接和资源清理。
- [x] 5. 接入前端并更新测试；双身份验证发送成功/失败重试、历史翻页、列表未读、已读回执、断线恢复、切换身份和退出。
- [x] 6. 根目录运行 mvn verify；执行前端 package.json 中已有检查；无头浏览器打开受影响页面，检查渲染、关键交互和控制台错误。
- [x] 7. 检查 SQL 初始化与迁移一致、Java 红线、依赖安全审计及 Git 差异，记录实际结果与局限。

测试替身、建表测试资源和低频验证工具只放 src/test 或既有前端 test。测试不需要真实生产账户。保留日志写入项目 log/（已被忽略）；不跳过测试或关闭检查。依赖审计如需额外工具或网络权限，先使用已有能力；不擅自安装。

## 10. 完成条件与状态

只有编译、相关自动化测试、前端实际渲染及双身份交互验证有证据后才报告完成。不能执行的项目逐项标明原因。交付列出文件、方法、验证命令和待办；不自动提交、迁移在线库或部署。

当前：后端、SQL 与前端接入已实施，完整构建通过；未执行项目库迁移、部署或 Git 提交。

## 11. 实施记录与复验方式

### 实现与方案细化

- ChatConversationAggregate 维护成员、500 字正文与已读边界；ChatServiceImpl 处理分页、重试去重及单调已读。
- ChatCaseImpl 按固定顺序锁定双方 Profile，再锁会话，避免同发送人在不同会话并发复用编号。跨域资料视图放在 Case，Controller 只做协议转换；事务提交后推送，推送失败不改变已提交结果。
- MysqlChatRepository 与 ChatMapper 显式映射三张表，批量装配当前页资料与消息，在数据库统计未读；初始化 SQL 与迁移 SQL 同步。
- 新增 GET /api/v1/chats/{id} 返回真实摘要；对方注销后保留历史并展示占位资料。chat_member.last_message_time 实际为非空，新会话取创建时间，不伪造消息。
- ChatWebSocketHandler 限制认证等待 10 秒、心跳空闲 75 秒、每用户 5 个连接、全局 2000 个连接、8 KiB 入站帧、64 KiB 发送缓冲和 5 秒发送时限；每 5 秒清理超时连接。默认同源 Origin 校验，小程序无 Origin 连接仍需 AUTH。
- useChats 接入真实分页、重试、连续序号补拉、身份隔离、25 秒心跳与 60 秒无 PONG 主动重连。HTTP 和 READ 回执单调合并；未覆盖新消息的已读位置不清空未读。
- 消息页、聊天页和帖子详情私信入口已接入。用户原有演示文件及未提交页面修改保留。

### 实际验证

- 根目录 mvn verify：259 项测试，零失败、零错误、零跳过，BUILD SUCCESS。
- ChatRulesTest、ChatApiTest：成员权限、正文/已读边界、创建收敛、发送重试、冲突、分页、未读、跨用户拒绝及注销后历史。
- ChatWebSocketTest：真实升级连接、消息与已读推送、PING/PONG、无效令牌拒绝。
- ChatTransactionTest：提交后才推送、保存失败回滚且不推送、推送失败不改变提交。
- MysqlChatRepositoryTest：空会话的真实适配器装配；MyBatis 全量映射及 PO/表字段一致性检查通过。
- ChatMysqlIT：本机 MySQL 连接级临时表中执行真实 Mapper，验证创建、去重、历史、统计与回滚；没有修改项目现有表。
- ChatBrowserIT：随机端口测试后端、H5 和两个隔离的无头 Chrome 身份，验证历史渲染、发送、实时接收、会话预览、390px 布局，运行时错误 0。截图仅存被忽略的 log/chat-browser/。
- 前端 type-check、13 项 Node 测试及微信小程序构建通过。
- 本次新增的 starter-websocket 3.5.16、spring-websocket/spring-messaging 6.2.19、tomcat-embed-websocket 10.1.59 经 OSV 查询未返回已知漏洞记录，结果在 log/chat-dependency-audit.json；不将其解释为无漏洞保证。

### 复验命令

在项目根目录使用本机已有 JDK 17：

```powershell
$env:JAVA_HOME = 'D:/java/dev/jdk17'
$env:Path = "$env:JAVA_HOME/bin;$env:Path"
mvn verify
mvn -pl scnu-campus-wall-app -am test '-Dtest=ChatMysqlIT,ChatBrowserIT' '-Dsurefire.failIfNoSpecifiedTests=false'
Push-Location scnu-campus-wall-frontend-weixin
npm run type-check
npm test
npm run build:mp-weixin
Pop-Location
```

MySQL 集成测试只允许本机数据库，读取既有配置和 .env，不输出凭据。浏览器集成测试需要现有 node_modules 及本机 Chrome；测试后关闭浏览器、Vite 和测试后端。

### 尚未执行

- 项目现有数据库需在确认目标后执行 docs/database/migrations/2026-12-07-chat.sql；本次没有执行迁移或部署。生产代理需支持 /ws/chat 升级并使用 WSS，仅支持单实例。
- 未开展共享表多连接并发压测、长时间慢网络稳定性测试及微信开发者工具真机交互验证；H5 浏览器验证和小程序编译不能替代这些验证。

### 完整依赖审计记录

对最终 Boot 产物的 72 项第三方运行时依赖查询 OSV（78 个库中另 6 个为本项目模块）。71 项坐标从 Maven 缓存还原，打包附带的 spring-boot-jarmode-tools 单独查询。完整结果在 log/chat-full-dependency-audit.json 和 log/chat-jarmode-audit.json。

现有 Spring Web/MVC 6.2.19 命中 3 条记录：

| 记录 | 触发条件 | 本次处理决定 |
| --- | --- | --- |
| [CVE-2026-47890](https://osv.dev/vulnerability/GHSA-j9f9-w8pj-32f8) | SSE 流渲染视图片段 | 源码未发现相关用法，记录并随 Spring 升级评估 |
| [CVE-2026-47884](https://osv.dev/vulnerability/GHSA-pc63-qcmh-9cmg) | XsltView 和隐式视图名称匹配 | 源码未发现相关用法，记录并随 Spring 升级评估 |
| [CVE-2026-59281](https://osv.dev/vulnerability/GHSA-549f-4rpc-3rw9) | 转义的 Errors 再按无参方法读取并渲染字段错误 | 源码未发现相关用法，聊天仅返回 JSON 并以文本插值展示；记录并随 Spring 升级评估 |

上述 Spring 版本随现有 Boot 版本管理，本次未调整。新增 WebSocket 组件未命中漏洞记录；审计不等于证明不存在漏洞。不得据此直接上线或忽略后续升级。
