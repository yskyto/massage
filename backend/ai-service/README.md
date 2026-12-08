# ai-service（客服智能体）

基于 **Spring AI 2.0.2 + 阿里云百炼（DashScope OpenAI 兼容模式）** 的 C 端在线客服 Agent。

## 功能

- **Chatbot**：`ChatClient` 会话 + `ChatMemory`（`MessageWindowChatMemory` 最近 20 轮窗口 + **Redis 持久化**）
- **Tool / Function Call**：`@Tool` 注册 5 组工具，模型按需调用，与聊天一体化
  - `queryMyOrder` / `queryMyOrders`：查本人订单（归属强制校验：userId 来自登录态）
  - `queryServiceItems` / `queryTechnician`：服务项目、技师资料（公开数据）
  - `queryClaimableCoupons` / `queryMyCoupons`：优惠活动、本人券
  - `queryKnowledgeBase`：**RAG 知识库检索**（规则/退改/活动/FAQ 等知识型问题，模型自主决定是否调用）
  - `escalateToHuman`：转人工（退款/取消/投诉/发票等敏感诉求强制转人工，模型不执行写操作）
- **会话安全（生产级）**：
  - 记忆存 Redis：`ai:chat:msg:{会话ID}`（Lua 原子替换 + TTL 7 天可配），多实例/重启不丢会话
  - 会话归属守卫：`ai:chat:owner:{会话ID}` 绑定创建者，续聊校验归属（过期 401 / 非本人 403）
  - 鉴权链路：网关 JWT 第一层验签（C 端用户公钥域）→ 服务内 `AiSessionResolver` 第二层会话校验（Feign user-service）→ 工具上下文携带 userId，杜绝越权

## RAG 知识库接入（B 形态：embedding + Qdrant 向量检索 + MySQL chunk 文本双写）

客服知识型问题（服务规则 / 退改政策 / 活动说明 / FAQ）经 `queryKnowledgeBase` 工具走**纯检索式 RAG**：
**问题向量化 → Qdrant 向量检索 top-k → 返回片段（payload 文本）→ 客服主模型基于片段生成答案**。
检索与生成解耦：答案风格受客服 system prompt 约束、走主备降级链、Trace 可审计检索命中片段。

**架构链路：**
```
离线（KbIndexController 触发）：文档 → 切 chunk（400字符/重叠80）→ 百炼 /embeddings → Qdrant collection ai_kb_vec（Cos 距离，维度动态探测）+ MySQL ai_kb_chunk 存文本（双写，幂等重建）
在线（queryKnowledgeBase 工具）：问题 → /embeddings → Qdrant search top-k（score_threshold=0.6 服务端过滤）→ payload 片段文本 → 主模型生成
```

**配置（`massage.ai.rag.*`，key 建议环境变量注入）：**
```powershell
$env:RAG_API_KEY = "sk-你的RAG密钥"   # 单独 RAG key（与聊天模型 key 独立）
# base-url / model 见 application.yml：OpenAI 兼容端点 + embedding 模型（如 qwen3.7-text-embedding-flash）
```

**关键设计：**
- **embedding 只做向量化，不做生成**（百炼 /embeddings；`EmbeddingClient`，批量≤10/批，按 index 排序）
- **向量存储 = Qdrant**（`QdrantVectorStore`，REST API 无协议层兼容问题）：collection `ai_kb_vec`（可配 `massage.ai.rag.qdrant-collection`，命名不含冒号等特殊字符），**Cos 距离**（score 1=相同/0=正交/-1=相反）；payload={source, seq_no, text}，检索一次拿全（with_payload）
- **point id 稳定**：MD5("{source}#{seqNo}") 前 8 字节取正 long → 幂等 upsert 覆盖，重建不产生脏点
- **chunk 文本 = MySQL 普通表**（`ai_kb_chunk`，8.0.x 可建）：**双写**保留为文本权威/审计（可回源重建），在线检索直取 Qdrant payload（单跳）
- **阈值防噪音**：`score-threshold`（相似度下限，默认 0.6）过滤无关命中；未命中返回"未检索到相关内容"
- **返回受控**：`max-return-chars`（默认 2000）截断片段拼装，防撑爆单轮上下文
- **降级闭环**：未配置 / 服务异常 / 未初始化 → 工具返回明确提示并引导转人工，绝不静默编造知识；显式连接 3s / 读取 30s 超时
- **系统提示词约束模型**：知识型问题必须查知识库、忠实于原文、不得改写政策细节（防幻觉）
- **密钥仅服务端持有**，不外泄前端

**初始化与验证（链路跑通步骤）：**
1. 确认本地 **Qdrant ≥ 1.x**（默认 127.0.0.1:6333，REST 健康检查 `/healthz`）且 MySQL 可达
2. 启动 ai-service 后触发索引示例库：`POST /ai/kb/index/sample`（内置 20 段按摩平台规则；生产由运营文档替换）
3. 对话测试："取消预约收费吗" → 观察工具命中"预约取消规则"片段

**知识库内容建议：** 退改规则（参数化后）、服务范围/时长说明、优惠券使用规则、投诉流程等；审核过后的权威文本入库，避免与提示词硬编码规则双轨不一致。chunk 切分为粗切（段落+固定窗口），上线建议换标题层级语义切分。

## 启动前配置

1. 设置百炼 API Key（环境变量，勿写进 yml）：
   ```powershell
   $env:DASHSCOPE_API_KEY = "sk-你的百炼key"
   ```
2. （可选）切换模型：`$env:AI_MODEL = "qwen-max"`，默认 `qwen-plus`。
3. 确认 Nacos（127.0.0.1:8848，namespace=dev）已启动，`common.yml` 已发布到配置中心。
4. 确认网关 `route.yml` 已发布（含 `ai-service` 路由段）。
5. 启动服务：`AiServiceApplication`（端口 8107），经网关访问 `/api/ai-service/**`。

## 接口

### 同步（兼容保留，新前端走流式）
`POST /api/ai-service/ai/chat`，Header：`Authorization: Bearer <C端用户token>`

```json
// 新建会话
{ "message": "我有哪些优惠券？" }
// 续聊（携带上次返回的 conversationId）
{ "message": "那我的订单到哪了？", "conversationId": "3f2a..." }
```

响应：

```json
{ "code": 0, "data": { "conversationId": "3f2a...", "reply": "您当前有 2 张可用优惠券：..." }, "message": "ok" }
```

### SSE 流式（新前端主入口）
`POST /api/ai-service/ai/chat/stream`，Header：`Authorization: Bearer <C端用户token>`（可选，游客可匿名） + `Accept: text/event-stream`，body 同同步接口。

**游客模式（匿名可聊）**：对话接口在网关白名单内（`/api/ai-service/ai/chat`、`/api/ai-service/ai/chat/stream`），未携带 token 的游客可直接发起对话（userId=null，会话归属绑定 `anon` 标识，游客会话仅游客可续）。携带 token 时仍严格校验（无效/过期 → 401，不静默降级）。涉及个人数据的工具（查订单 / 查我的券）在工具层返回登录引导文案，由 LLM 组织成自然语言引导登录；公共知识（RAG / 可领优惠券 / 服务项目 / 转人工）游客可用。RAG 索引等管理接口（`/ai/kb/**`）不在白名单，仍要求登录。

事件协议（`event:` + `data:` 两行一组，data 为 JSON）：

```text
event: delta   data: {"type":"delta","content":"增量文本","conversationId":"..."}
event: done    data: {"type":"done","conversationId":"...","replySource":"PRIMARY","promptTokens":120,"completionTokens":85,"totalTokens":205}
event: error   data: {"type":"error","content":"兜底或错误消息","conversationId":"..."}
```

- 前置错误（401 未登录 / 403 无权访问会话 / 429 咨询量大）**在建立流之前以普通 JSON 返回**，前端按 HTTP 状态处理
- 流内降级：主模型失败自动切备用（前端无感知，仅 done 的 replySource 体现）；主备均失败发 `error` 事件（规则兜底回复）
- done 事件即流结束标志，前端以 done 收尾（清 loading / 存 conversationId 供续聊）
- **注意**：`EventSource` 只支持 GET，本接口是 POST——前端需用 `fetch` + `ReadableStream` 逐行解析 `data:`，或用 `@microsoft/fetch-event-source` 等库

curl 示例（同步）：

```powershell
curl.exe -X POST "http://127.0.0.1:8000/api/ai-service/ai/chat" `
  -H "Authorization: Bearer <token>" -H "Content-Type: application/json" `
  -d '{\"message\":\"我的订单到哪了？\"}'
```

## 架构要点

```
C 端 → 网关(8000, JWT验签 + RequestRateLimiter 用户维度限流)
   → /api/ai-service/ai/chat(stream) → ChatConcurrencyGuard（Semaphore 并发闸门）
   → ChatClient（系统提示词 + ChatMemory 历史 + 当前消息 + toolContext{userId}）
   → 兜底链：主模型 qwen-plus（SDK 级重试）→ 备用模型 qwen-flash → 规则兜底回复
   ⇄ @Tool：queryMyOrder / queryServiceItems / queryClaimableCoupons / queryKnowledgeBase / escalateToHuman ...
   → Feign → trade/technician/ops/user-service    |    → 百炼 /embeddings + MySQL 向量检索（知识库片段）
   → 流式出口：SseEmitter（delta/done/error）→ 前端逐字渲染
```

## 生产可靠性（V1 四件套）

针对"大模型调用失败"与"调用负荷超大"两条生产主线，落地四道防线：

**① 重试（每调用级，实际生效层）**
OpenAI 2.0 新 SDK（openai-java）客户端在请求内部自带指数退避 + 抖动重试；通过 `massage.ai.chat.retry.max-attempts`（默认 2，不含首次）/ `timeout-millis`（默认 30s）控制，主/备模型各自生效。`spring.ai.retry.*` 同时保留为框架标准属性（防御纵深，供 RestClient 类模型客户端）。SDK 仅重试 429/5xx/网络错误，4xx 直接失败不空耗。

**② 双模型降级**
主模型（默认 qwen-plus）调用失败或返回空 → 自动以备用模型（qwen-flash）重试同一段对话；备用也失败 → 规则兜底回复（含"稍后再试 / 帮助与反馈留言 / 人工热线"可执行替代路径）。配置：`massage.ai.chat.fallback.*`。两段调用工具链全只读，重放安全。

**③ 并发控制（单机线程保护）**
`ChatConcurrencyGuard`：Semaphore 限制**单实例**并发 LLM 调用数（`massage.ai.chat.concurrency.max-permits`，默认 50），超限等待 `acquire-timeout-millis`（默认 1.5s）后 429 快速失败。**注意：Semaphore 是进程内计数，阈值语义为"每实例"**——3 副本部署时全局并发上限是 150 而非 50；全局并发维度由 Sentinel 承担（见下节）。

**④ 网关限流（入口第一道）**
route.yml 的 ai-service 路由挂 `RequestRateLimiter`（Redis 令牌桶），`key-resolver=#{@userKeyResolver}` 按用户维度限流（JWT subject=userId，无有效 token 回落 IP）。参数 `massage.ai.chat.rate-limit.replenish-rate`（默认 10/s）/`burst-capacity`（默认 20）。

**V1 边界（魔鬼代言人自检）**
- 限流阈值是默认值，上线前需压测标定；管理端/测试/白名单 IP 需放行
- 规则兜底回复不可太敷衍，必须含替代路径（已内置）
- MQ 排队属 V2（依赖 G 基建），V1 以"快速失败 + 用户可接受排队提示"兜住

## 全局并发控制（Sentinel 对接）

三层并发防线各司其职：**网关 Redis 令牌桶**（全局 QPS，按用户）→ **Sentinel**（LLM 调用并发数，可跨实例）→ **Semaphore**（单 JVM 线程保护）。Sentinel 补齐了"QPS 不高但慢请求堆积"的盲区。

**已落地（本地模式 + Dashboard 对接）：**
- 资源：`ai:chat:llm-call`，流控规则 `FLOW_GRADE_THREAD`（并发调用数模式），默认 count=50（`massage.ai.sentinel.concurrency`，与 Semaphore 对齐）
- Dashboard：`127.0.0.1:8858`（本地已部署，勿重复启动），客户端经 transport（api-port 8719，冲突自动 +1）心跳上报；应用名 `ai-service`，登录后可在「机器列表」看到实例、在「流控规则」看到资源与规则、在「实时监控」看通过/拒绝曲线
- 接入点：`ChatSentinelGuard`（`SphU.asyncEntry`，entry/exit 跨线程配对，适配 SSE 流式），触发流控 → 429 快速失败，与并发闸门文案一致
- 规则来源：Nacos 数据源（`massage.ai.sentinel.nacos.enabled=true` 时从 `ai-service-flow-rules` 热更新，JSON 见下）或代码默认规则兜底

**集群模式（全局精确并发，需 Token Server）：**
Sentinel 本地模式统计的是单机并发，跨实例精确限制需集群流控。启用步骤：
1. 部署 Token Server（sentinel 官方无 docker 镜像，用独立 Spring Boot 应用引入 `sentinel-cluster-server-default`，监听 11181 与 Dashboard 同网可通）
2. `massage.ai.sentinel.cluster-enabled=true`，配 `token-server-host/port`、`cluster-flow-id`（全局唯一，如 100）
3. 规则经 Nacos 下发（或 dashboard 推送），`clusterMode: true` + `thresholdType: 1`（全局阈值）
4. Token Server 未就绪时集群初始化失败仅告警并回退本地模式，不会阻断启动

**Nacos 规则 JSON 示例**（dataId=`ai-service-flow-rules`）：

```json
[{"resource":"ai:chat:llm-call","grade":1,"count":150,"clusterMode":false,"controlBehavior":0}]
```

**验证路径**：起服务 → Dashboard 机器列表出现 `ai-service` → 压测触发并发 → 实时监控出现拒绝点 → 观察 429 文案返回。

## 量化评估体系（数据地基已就位）

不能只看"回答好不好看"，按五层指标评估（详见架构评审文档）：
业务价值（拦截率/解决率/CSAT）→ 回答质量（关键事实差错率/工具准确率/转人工恰当率）→ 可靠性（成功率/降级率/P95-P99/429率）→ 成本（token/单会话成本）→ 安全（越权率/幻觉率）。

**已落地的数据地基：**
- **会话 Trace 埋点**（`telemetry/ChatTraceRecorder`）：每次对话记录 模型/耗时/finishReason/工具触发/token 用量/回复来源(PRIMARY/FALLBACK/RULE)/回复全文
  - 结构化日志：每行 `CHAT_TRACE {json}`，供 ELK/Loki 聚合 P95-P99、降级率、429 率、成本
  - Redis 近期队列：`ai:chat:trace:{conversationId}`（TTL 与会话一致，最多 100 条），供离线逐会话复核幻觉/关键事实/转人工恰当性
  - 埋点失败绝不影响主链路（仅记日志）
- **离线评测集骨架**（`evaluation/golden-set.yaml`）：6 域 × 5 条 = 30 条（订单/技师/券/RAG/转人工边界/越权安全），含期望工具、关键事实断言、红线标记；红线用例必须全过才允许上线。灌真实数据后接入回归脚本

**待补（依赖业务侧/运营）**：CSAT 会话后评价（client-service）、24h 重复咨询率（解决率近似）、运营报表看板。

## 会话记忆持久化（MySQL 权威存储，Redis 热缓存）

**分层定位**：Redis（`ai:chat:msg:{conv}`，TTL 7 天）= 热缓存，承载实时读写；MySQL（`massage_ai` 库）= **权威存储**，对话结束异步落库，Redis 过期/重启可回源重建；ELK = 冷仓（Trace 日志，分析用）。

**开启步骤**：
1. 执行建表脚本：`ai-service/sql/ai_chat.sql`（建库 `massage_ai` + `ai_chat_session` / `ai_chat_message` 两表）
2. `massage.ai.chat.persistence.enabled=true`（默认关，防止未建库时启动即崩）

**关键设计**：
- **幂等键**：`conversation_id + seq_no`（唯一索引），异步落库并发/重试不产生重复消息；seq 起点=落库前已写入数（先读后 upsert，避免跳过区间）
- **异步旁路**：`@Async("chatPersistenceExecutor")` 独立线程池（core2/max4/queue1000，DiscardOldest）；写库失败仅记日志 + Trace 离线补，绝不影响对话主链路
- **硬事实兜底**：金额/状态等硬事实以工具实时返回为准（记忆/摘要均为参考）

## 上下文组装（token 预算治理：问题"历史全塞导致超长/准确率低"）

每轮发给模型的上下文 = **状态前置 + 摘要替换 + token 预算裁剪**，绝不把全部历史原文塞进去：

| 环节 | 机制 | 解决的问题 |
|---|---|---|
| 状态前置 | 对话后异步抽会话状态 JSON（意图/订单/技师/券/金额）放 prompt 最前 | lost-in-the-middle（中间位置召回率低）；关键事实前置 |
| 摘要替换 | 历史超预算时，最老部分替换为滚动摘要（qwen-flash 生成） | 语义连续性 vs 窗口上限的矛盾 |
| token 预算裁剪 | `context.max-tokens`（默认 8000），从最老逐条裁剪 | 轮数≠token（工具结果一轮=2000t）；永不超窗口 |

**配置**：`massage.ai.chat.context.*`（max-tokens / summary-max-tokens / state-extraction-enabled / summary-enabled）。

**选型说明（有依据的取舍）**：
- **自研 `ChatTokenCountEstimator`** 而非 JTokkitTokenCountEstimator：JTokkit 按 OpenAI GPT 词表估算，对百炼 qwen 偏差更大且引入 jtokkit 依赖；自研按中英特征（1 汉字≈1 token、英文≈0.3/字符）估算，误差 ±15% 用于粗粒度预算可接受，上线后按 Trace 的真实 usage 校准
- **自研 `ChatContextManager`** 而非 LastMaxTokenSizeContentPurger：purger 的 purgeExcess 只按 MediaContent 移除最早消息、不感知摘要/状态注入；自研在同一处统一承载"预算+摘要+状态"三段式组装
- **摘要/状态模型走 qwen-flash**（低成本旁路），且 `tryAcquireNow` 非阻塞拿并发许可——高峰拿不到直接放弃，不抢主链路

**降级链**：摘要/状态抽取失败 → 仅记日志，回退纯预算裁剪（purge 最老），主链路无感。

## 后续升级路径（V2+）

- **Sentinel 集群流控上线**：部署 Token Server 后把 `cluster-enabled` 切 true，本地模式→全局精确并发（规则/验证路径见上节）
- **RAG 链路增强**：① chunk 粗切换标题层级语义切分；② 召回率回归（golden-set 的 RAG 域用例按命中片段核对）；③ 多知识库隔离与引用溯源（片段元数据带文档版本/更新时间）
- **同会话强串行**：并发写为最后写入生效；需要强一致时在 Redis 上加会话级分布式锁
- **Spring AI 2.1 Session API**：2.1 GA（2026-11）后迁移，`ChatMemory` 将弃用
