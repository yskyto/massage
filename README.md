# Massage · 同城上门服务预约平台

基于 Spring Boot 4 + Spring Cloud Alibaba 的微服务工程，内置一个基于 Spring AI 的**工具调用（Tool Calling）客服 Agent**，用于探索大模型能力接入既有业务系统的工程实践。

> A microservice platform for on-demand home services, featuring a Spring AI based tool-calling customer service agent.

<p>
<img alt="Java" src="https://img.shields.io/badge/Java-17-orange">
<img alt="Spring Boot" src="https://img.shields.io/badge/Spring%20Boot-4.0.0-brightgreen">
<img alt="Spring Cloud" src="https://img.shields.io/badge/Spring%20Cloud-2025.1.0-brightgreen">
<img alt="Spring AI" src="https://img.shields.io/badge/Spring%20AI-2.0.2-blue">
<img alt="Vue" src="https://img.shields.io/badge/Vue-3.5-42b883">
<img alt="License" src="https://img.shields.io/badge/License-Apache%202.0-blue">
</p>

---

## 目录

- [项目概述](#项目概述)
- [功能特性](#功能特性)
- [系统架构](#系统架构)
- [AI 客服 Agent 设计](#ai-客服-agent-设计)
- [技术栈](#技术栈)
- [模块与端口](#模块与端口)
- [目录结构](#目录结构)
- [快速开始](#快速开始)
- [配置说明](#配置说明)
- [数据库](#数据库)
- [已知限制](#已知限制)
- [Roadmap](#roadmap)
- [License](#license)

---

## 项目概述

同城上门服务类业务（技师预约、上门服务、订单履约）的咨询量集中在少数几类问题上：服务项目与价格、订单状态与进度、优惠券适用规则、退款与改约政策。这类问题有两个特点：

1. **答案依赖实时业务数据**。用户问"我的订单到哪了"，答案只存在于订单库里，靠静态知识库答不了。
2. **政策类问题需要忠实原文**。退改规则、服务保障条款一旦被模型改写，就是纠纷来源。

纯关键词问答机器人处理不了第一种，直接让大模型自由发挥又解决不了第二种。本项目的做法是：**把业务能力封装成工具交给模型调用，把政策知识做成可检索的知识库，并对模型的自主性划出明确边界**。

同时补齐了这类服务真正上线所需的工程配套：会话上下文与成本控制、模型故障降级、并发与流量防护、回答质量的自动化回归。

> 本项目为个人完整实现的技术验证工程，用于验证大模型 Agent 在业务系统中的落地路径，不含真实线上流量。代码结构与配置规范按可演进标准设计，欢迎讨论与指正。

---

## 功能特性

### 业务侧

- **C 端 H5**：服务项目浏览、技师查看、下单预约、地址管理、优惠券、订单跟踪
- **技师端**：入驻与资质、服务项目管理、接单履约
- **管理后台**：用户 / 技师 / 订单 / 退款 / 财务 / 优惠券 / 秒杀 / 门店 / 区域 / RBAC 权限
- **AI 客服**：对话式咨询，可查询本人订单、服务项目、优惠券，可检索服务政策，可转人工

### 工程侧

- **微服务拆分**：14 个 Maven 模块，父子 POM 统一版本治理，Feign SDK 独立成包
- **BFF 聚合层**：C 端与后台各自有聚合服务，避免前端拼装数据、权限无承载层
- **统一返回与异常**：全链路 `MassageResult<T>` + 全局异常处理 + 健康检查接口
- **配置外置**：Nacos 配置中心集中管理公共配置与网关路由
- **AI 服务可观测**：会话追踪、token 成本账单、RAG 命中统计、评测报告

---

## 系统架构

### 整体分层

```mermaid
graph TB
    subgraph FE["前端层"]
        C["C 端 H5<br/>Vue 3 + TS + Vite"]
        A["管理后台<br/>Vue 3 + TS + Vite"]
    end

    subgraph GW["接入层"]
        G["api-gateway :8000<br/>路由分发 / JWT 鉴权 / 限流"]
    end

    subgraph BFF["聚合层 BFF"]
        CS["client-service :8101<br/>C 端·技师端·代理商端"]
        AS["admin-service :8102<br/>后台 RBAC"]
    end

    subgraph SVC["业务服务层"]
        US["user-service :8103<br/>用户与认证"]
        TS["technician-service :8104<br/>技师与服务项目"]
        TR["trade-service :8105<br/>交易·派单·评价"]
        OS["ops-service :8106<br/>代理商·营销·消息·文件"]
    end

    subgraph AIS["AI 服务层"]
        AI["ai-service :8107<br/>对话编排 / 工具调用 / RAG / 记忆 / 评测"]
    end

    subgraph INF["基础设施"]
        MY[("MySQL<br/>5 个库")]
        RD[("Redis<br/>会话·缓存")]
        QD[("Qdrant<br/>向量检索")]
        NA["Nacos<br/>注册·配置"]
        SE["Sentinel<br/>流量防护"]
    end

    LLM["大模型服务<br/>OpenAI 兼容接口"]

    C --> G
    A --> G
    G --> CS
    G --> AS
    G --> AI
    CS --> US
    CS --> TS
    CS --> TR
    CS --> OS
    AS --> US
    AS --> TS
    AS --> TR
    AS --> OS
    AI -. Feign .-> TR
    AI -. Feign .-> TS
    AI --> QD
    AI --> RD
    AI --> MY
    AI --> LLM
    CS --> MY
    CS --> RD
    NA -.-> SVC
    NA -.-> AIS
    SE -.-> G
```

### 请求链路

```
浏览器 → Gateway(/api/{service}/**) → StripPrefix 剥掉 /api 与服务名两级
       → 聚合服务（会话/RBAC 校验 + Feign 聚合）
       → 功能服务（原子能力，不直接对外）
```

功能服务之间通过独立的 `*-service-api` SDK 包通信（Feign 契约 + DTO + 自动配置），消费方依赖即可用，无需显式开启 Feign。

### 一次 AI 对话的时序

```mermaid
sequenceDiagram
    autonumber
    participant U as 用户
    participant G as Gateway
    participant AI as ai-service
    participant M as 大模型
    participant T as 业务工具
    participant R as RAG 检索

    U->>G: POST /api/ai-service/chat
    G->>AI: 转发（携带会话标识）
    AI->>AI: 会话校验 → 并发闸门 → 装载记忆与画像
    AI->>M: 系统提示 + 历史消息 + 工具定义
    M-->>AI: 请求调用工具（function calling）
    alt 业务数据类问题
        AI->>T: 订单 / 服务项目 / 优惠券查询
        T-->>AI: 结构化结果
    else 政策知识类问题
        AI->>R: 向量检索 top-k + 阈值过滤
        R-->>AI: 命中片段与相似度
    end
    AI->>M: 工具结果作为观察结果回传
    M-->>AI: 最终回答（流式）
    AI-->>U: SSE 逐块推送
    AI->>AI: 异步抽取画像与摘要、token 记账、链路埋点
```

---

## AI 客服 Agent 设计

这是本项目的核心部分，按"能力 / 约束 / 成本 / 质量"四个维度组织。

### 1. 工具层（Agent 能做什么）

服务提供 5 个工具，通过 Spring AI 的 `@Tool` 注册到 ChatClient：

| 工具 | 职责 | 权限边界 |
|---|---|---|
| `OrderQueryTool` | 查询当前用户订单状态与进度 | 只读，强制按登录用户过滤 |
| `ServiceItemQueryTool` | 查询服务项目、价格、时长 | 只读 |
| `CouponQueryTool` | 查询用户可用券与适用规则 | 只读 |
| `KnowledgeBaseQueryTool` | 检索服务政策知识库 | 只读，返回带来源标注 |
| `HumanHandoffTool` | 转人工，创建工单 | 写操作，不受模型自由裁量 |

**设计原则：读操作交给模型自主决策，写操作（退款、改约、投诉升级）一律走转人工。** 模型负责"理解用户想干什么、需要什么数据"，不负责"直接改变业务状态"。工具调用链外层统一包了日志记录与异常兜底，工具异常会被转成模型可理解的结构化错误文本，避免一次失败把整轮对话打断。

### 2. 知识库与 RAG

```
文档 → 分块（400 字符 / 80 重叠）→ 向量化 → 写入向量库
用户提问 → 向量化 → top-k 检索 → 阈值过滤 → 拼装上下文 → 模型作答
```

- **向量库抽象**：`KbVectorStore` 接口（schema 初始化、集合状态、按来源删除、批量写入、top-k 检索），业务代码只依赖接口。当前实现为 `QdrantVectorStore`，通过 `massage.ai.rag.store-type` 条件装配；新增向量库只需实现接口，不改业务代码
- **阈值过滤上移**：检索接口只返回命中与分数，相似度阈值由调用方控制——避免把某个向量库特有的服务端过滤能力写进抽象层
- **知识库幂等重建**：按来源（source）先删向量、再删业务表分片、再重新写入，整个过程在一个事务编排内完成，重复导入不会产生脏数据
- **FAQ 二级缓存**：高频问题走缓存直出，命中与未命中分别设置 TTL，降低重复向量化与检索开销
- **可观测**：每次检索记录命中数、相似度分布与耗时，管理后台可视化

> 说明：向量库抽象层预留了 Milvus 的落位，当前仓库只包含 Qdrant 实现。

### 3. 会话与记忆

长会话是这类服务的主要成本来源，也是上下文溢出的主要来源。做法是分层：

| 层 | 载体 | 作用 |
|---|---|---|
| 短期窗口 | Redis（`MessageWindowChatMemory`） | 最近若干轮对话，直接进 prompt |
| 持久化全量 | MySQL（会话 / 消息表） | 历史可回源、可审计、可重建上下文 |
| 会话画像 | MySQL（画像表） | 用户偏好、关注点，按轮次异步抽取 |
| 摘要压缩 | MySQL（摘要字段） | 早期对话压缩成摘要，替代原始消息 |
| 对话状态 | 内存状态机 + 持久化 | 记录当前处于咨询 / 待确认 / 已转人工等阶段 |

配合 token 预算裁剪：每轮组装 prompt 前估算 token，超预算时按"摘要 → 画像 → 历史窗口"的优先级裁剪，保证单轮请求不超模型上下文上限。

### 4. 可靠性

- **多模型降级链**：主模型超时或报错时按顺序切换备用模型，避免单点故障导致对话整体不可用
- **重试与退避**：模型调用失败按策略重试，重试耗尽后才触发降级
- **双层限流**：
  - 集群层：Sentinel 控制入口 QPS，规则可在控制台动态下发
  - 单机层：信号量控制在途的流式调用数量——LLM 流式响应单次占用时间长，QPS 限流管不住并发存量，这一层防止长连接打满线程池与连接池
- **护栏**：敏感词前置拦截，命中直接返回兜底回复，不进入模型调用，既降风险也省成本
- **降级兜底**：知识库未配置、索引未建立、向量库不可达等场景，工具返回明确的不可用提示，让模型如实告知用户，而不是编造答案

### 5. 质量与成本

- **离线评测**：用例集按业务域组织（订单、技师、优惠券、知识库、转人工、安全 6 个域，共 30 条），由评审模型从工具调用正确性、事实一致性、安全性、表达质量四个维度打分
- **CI 门禁**：评测可作为构建流水线的一环执行，Prompt 或模型变更后自动回归，指标下降则阻断
- **工具调用留痕**：每次工具调用的入参、出参、耗时被记录，用于事后定位"模型该调没调""调了但用错了"两类问题
- **成本账单**：按会话维度统计输入 / 输出 token 与费用，支持按模型、按日期聚合，管理后台可查

---

## 技术栈

| 分类 | 技术 | 版本 |
|---|---|---|
| 语言 | Java | 17 |
| 基础框架 | Spring Boot | 4.0.0 |
| 微服务 | Spring Cloud | 2025.1.0 |
| 微服务 | Spring Cloud Alibaba | 2025.1.0.0 |
| AI | Spring AI | 2.0.2 |
| 持久层 | MyBatis-Plus | 3.5.15（`mybatis-plus-spring-boot4-starter`） |
| 数据库 | MySQL | 8.0+ |
| 缓存 | Redis | 7.0+ |
| 向量库 | Qdrant | 1.x |
| 注册与配置 | Nacos | 3.x |
| 流量防护 | Sentinel | 1.8.9 |
| 前端 | Vue 3.5 / TypeScript 5.6 / Vite 6 / Pinia / Vue Router / Axios | — |
| 构建 | Maven 3.6.3+ | — |

> 版本配套关系需要注意：Spring Boot 4 需要 Spring Cloud 2025.1.0 与 Spring Cloud Alibaba 2025.1.0.0，MyBatis-Plus 必须使用 Boot 4 专用 starter，混用会导致启动失败。

---

## 模块与端口

| 模块 | 端口 | 数据库 | 说明 |
|---|---|---|---|
| `api-gateway` | 8000 | — | 网关：路由、鉴权、限流、多端区分 |
| `client-service` | 8101 | — | C 端 / 技师端 / 代理商端聚合（BFF） |
| `admin-service` | 8102 | — | 管理后台聚合（BFF）+ RBAC |
| `user-service` | 8103 | `massage_user` | 用户与认证：注册登录、实名、地址、RBAC |
| `technician-service` | 8104 | `massage_technician` | 技师与服务：入驻、资质、信用分、服务项目 |
| `trade-service` | 8105 | `massage_trade` | 交易：下单、支付结算、派单、评价 |
| `ops-service` | 8106 | `massage_ops` | 运营：代理商、营销、消息、文件 |
| `ai-service` | 8107 | `massage_ai` | AI 客服 Agent：对话、工具、RAG、记忆、评测、成本 |
| `massage-common` | — | — | 统一返回、异常、基础实体、常量（零 Web 依赖） |
| `massage-web` | — | — | 统一异常处理、健康检查、Web 自动配置 |
| `*-service-api` ×4 | — | — | Feign 契约门面 + DTO + 自动配置 |

---

## 目录结构

```
massage/
├── backend/                         后端工程（父 POM 统一版本治理）
│   ├── massage-common/              公共工具与基础类型
│   ├── massage-web/                 Web 基础设施与自动配置
│   ├── user-service-api/            用户服务 SDK
│   ├── technician-service-api/      技师服务 SDK
│   ├── trade-service-api/           交易服务 SDK
│   ├── ops-service-api/             运营服务 SDK
│   ├── api-gateway/                 网关
│   ├── client-service/              客户端聚合 BFF
│   ├── admin-service/               管理端聚合 BFF
│   ├── user-service/                用户与认证
│   ├── technician-service/          技师与服务项目
│   ├── trade-service/               交易与派单
│   ├── ops-service/                 运营
│   ├── ai-service/                  AI 客服 Agent（详见下）
│   ├── config/                      Nacos 配置模板
│   └── sql/                         建库建表脚本
├── frontend/                        C 端 H5（Vue 3 + TS）
├── frontend-admin/                  管理后台（Vue 3 + TS）
├── design/                          视觉设计稿
└── README.md
```

`ai-service` 内部按职责分包：

```
ai-service/src/main/java/com/massage/ai/
├── config/          装配与配置属性（ChatClient、记忆、限流、护栏、持久化）
├── controller/      接口层：chat / rag / eval / cost
├── service/
│   ├── chat/        对话编排、会话流程、模型降级、Prompt 组装、流式事件映射
│   ├── extract/     异步抽取：用户画像、对话状态、会话摘要
│   ├── persistence/ 会话与消息落库
│   ├── reliability/ 并发闸门、Sentinel 入口防护
│   └── cost/        token 成本账单
├── tool/            5 个业务工具 + 抽象基类
├── rag/
│   ├── store/       向量库抽象接口
│   ├── store/qdrant/ Qdrant 实现
│   ├── cache/       FAQ 缓存
│   ├── model/       检索结果与写入模型
│   └── *.java       索引编排、知识源管理、向量化客户端、埋点
├── memory/          Redis 会话记忆仓储
├── state/           对话状态机
├── telemetry/       链路追踪与埋点
├── tokenizer/       token 估算
├── eval/            评测服务、评委、用例加载、CI 执行、报告存储
├── debug/           调试 Advisor、工具调用日志与异常兜底
├── auth/            会话解析与守卫
├── entity/          持久化实体
├── mapper/          MyBatis-Plus Mapper
└── vo/              请求与响应对象
```

---

## 快速开始

### 前置依赖

| 组件 | 版本要求 | 说明 |
|---|---|---|
| JDK | 17+ | Spring Boot 4 最低要求 |
| Maven | 3.6.3+ | — |
| MySQL | 8.0+ | 5 个业务库 |
| Redis | 7.0+ | 会话记忆、缓存 |
| Nacos | 3.x | 注册中心 + 配置中心 |
| Qdrant | 1.x | 向量检索（可选，不启用 RAG 时可跳过） |
| Node.js | 18+ | 前端构建 |
| 大模型服务 | OpenAI 兼容接口 | 需自行准备 API Key |

### 步骤

**1. 建库建表**

```bash
mysql -u root -p < backend/sql/init.sql
mysql -u root -p < backend/ai-service/sql/ai_chat.sql
mysql -u root -p < backend/ai-service/sql/ai_kb.sql
```

**2. 导入 Nacos 配置**

把 `backend/config/common.yml` 与 `backend/config/route.yml` 以同名 dataId 导入 Nacos（group 为 `DEFAULT_GROUP`）。

**3. 生成 JWT 密钥**

`backend/config/GenJwtKeys.java` 是一个 RSA 密钥对生成工具，编译后传入输出路径即可：

```bash
cd backend/config
javac GenJwtKeys.java
java GenJwtKeys jwt-dev/private.key.b64 jwt-dev/public.key.b64
```

生成结果放入 `backend/config/jwt-dev/`，该目录已在 `.gitignore` 中，不会进入仓库。也可以直接用 `openssl` 生成 RSA 2048 密钥对再转 Base64。

**4. 配置环境变量**

```bash
# Linux / macOS
export DASHSCOPE_API_KEY=你的模型服务密钥
export RAG_API_KEY=你的向量化服务密钥
export DB_USERNAME=root
export DB_PASSWORD=你的数据库密码
```

```powershell
# Windows PowerShell
$env:DASHSCOPE_API_KEY = "你的模型服务密钥"
$env:RAG_API_KEY = "你的向量化服务密钥"
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "你的数据库密码"
```

**5. 编译并启动后端**

```bash
cd backend
mvn clean install -DskipTests
```

启动顺序：`api-gateway`(8000) → `client-service` / `admin-service`(8101/8102) → 4 个业务服务(8103~8106) → `ai-service`(8107)。

单模块调试：

```bash
cd backend/trade-service
mvn spring-boot:run
```

**6. 启动前端**

```bash
cd frontend && npm install && npm run dev
cd frontend-admin && npm install && npm run dev
```

---

## 配置说明

### 配置分层

| 位置 | 内容 |
|---|---|
| Nacos `common.yml` | 数据源、Redis、MyBatis-Plus、Jackson（各服务共享） |
| Nacos `route.yml` | 网关路由（仅网关引用） |
| 各服务 `application.yml` | 端口、应用名、Nacos 地址、库名 |
| `ai-service/application.yml` | 模型、RAG、记忆、限流、评测、成本等业务参数 |

### AI 服务关键配置

```yaml
massage:
  ai:
    rag:
      enabled: true
      store-type: qdrant          # 向量库实现选择
      qdrant-collection: ai_kb_vec
      top-k: 3
      score-threshold: 0.6
      chunk-size: 400
      chunk-overlap: 80
```

模型、提示词、记忆窗口、并发上限、限流阈值等均通过 `application.yml` 中的属性类绑定，无硬编码。

> 所有密钥一律通过环境变量注入，仓库内不包含任何真实凭据。若发现配置项遗漏，请提 Issue。

---

## 数据库

| 库 | 主要表 |
|---|---|
| `massage_user` | `t_user`、`t_user_address`、`t_admin_user` 及 RBAC 相关表 |
| `massage_technician` | `t_technician`、`t_technician_location`、`t_service_category`、`t_service_item` |
| `massage_trade` | `t_order`、`t_order_fulfill_log`、`t_dispatch_log`、`t_commission_record`、`t_payment_flow`、`t_review` |
| `massage_ops` | `t_agent`、`t_coupon`、`t_user_coupon` |
| `massage_ai` | `ai_chat_session`、`ai_chat_message`、`ai_user_profile`、`ai_kb_chunk` |

建表脚本见 `backend/sql/` 与 `backend/ai-service/sql/`。其中 `massage_ai` 库由 `ai_chat.sql` 负责创建，`ai_kb.sql` 只建表，执行顺序不能颠倒。

---

## 已知限制

诚实说明当前边界，避免误用：

- **无真实流量**：项目在本地环境验证，未承载生产并发，性能数据不代表线上表现
- **向量库单一实现**：抽象层已就位，但只提供了 Qdrant 实现，Milvus 等需自行补充
- **管理端鉴权为演示级**：RBAC 使用请求头携带角色做校验，正式环境需替换为基于 Redis 会话与权限表的实现
- **工具自主性不做强路由**：工具选择由模型根据提示词与工具描述自主决定，未做前置意图路由；对强一致要求的场景需自行补充确定性路由
- **评测集规模有限**：用例覆盖主要业务域，但不足以做统计学意义上的质量结论
- **前端无组件库**：样式为手写实现，未引入 UI 框架

---

## Roadmap

- [ ] 补齐 Milvus / pgvector 向量库实现，验证抽象层可移植性
- [ ] 增加前置意图路由，对强一致场景提供确定性工具选择
- [ ] 对话回答引用溯源：展示知识库来源片段与位置
- [ ] 管理端鉴权切换为完整的会话 + 权限表实现
- [ ] 补充 Docker Compose 一键启动本地依赖
- [ ] 补充核心链路的自动化测试

---

## 贡献

欢迎提 Issue 讨论架构设计、Agent 实现或 RAG 工程化相关话题。提交 PR 前请确保：

- 不包含任何真实密钥、密码或个人数据
- 保持既有代码风格与分包约定
- 新增依赖需说明用途

---

## License

[Apache License 2.0](LICENSE)

Copyright 2026 Yang Ning

本项目仅用于学习与技术验证，不提供任何形式的生产环境保障。用于商业场景前请自行评估安全性、合规性与成本。