# massage — 同城上门 O2O 预约平台（微服务工程）

> 技术栈：Spring Boot 4.0.0 + Spring Cloud 2025.1.0 + Spring Cloud Alibaba 2025.1.0.0 + MyBatis-Plus 3.5.15 + MySQL + Redis + Nacos
> JDK 17（最低要求，兼容至 26）· Maven 3.6.3+

## 一、模块结构（父子 POM 模块化，2026-09-29 服务粒度重构版）

```
massage/                      父 POM（依赖版本统一管理）
├── config/
│   ├── common.yml            公共配置模板（数据源/Redis/MyBatis-Plus/Jackson，复制到 Nacos）
│   └── route.yml             网关路由模板（6 条服务路由，复制到 Nacos）
├── massage-common            纯工具层：MassageResult 统一返回、MassageResultCode、BusinessException、实体基类、常量（零 web 依赖）
├── massage-web               Web 基础设施：统一异常处理、health 接口、自动配置（仅依赖 spring-web，MVC/WebFlux 通用）
│
│   ── 功能服务 SDK（Feign 契约门面 + DTO，消费方依赖即用）──
├── user-service-api          用户服务 SDK：UserFeignFacade + DTO
├── technician-service-api    技师服务 SDK：TechnicianFeignFacade + DTO
├── trade-service-api         交易服务 SDK：TradeFeignFacade + DTO
├── ops-service-api           运营服务 SDK：OpsFeignFacade + DTO
│
├── api-gateway               网关：路由分发、鉴权、限流、多端区分（端口 8000）
│
│   ── 聚合服务（BFF，各端统一入口）──
├── client-service           客户端聚合（BFF）：C端/技师端/代理商端 会话与权限 + 数据聚合（8101）
├── admin-service            管理端聚合（BFF）：后台 RBAC 权限 + 运营数据聚合（8102）
│
│   ── 功能服务（数据与业务逻辑，仅供聚合服务经 Feign 调用）──
├── user-service             用户与认证：注册登录、实名、地址、RBAC（原 user + auth）（8103）
├── technician-service       技师与服务：入驻、资质、信用分、服务项目（原 technician + service-item）（8104）
├── trade-service            交易：下单、支付结算、派单、评价（原 order + payment + lbs-dispatch + review）（8105）
└── ops-service              运营：代理商、营销、消息、文件（原 agent + marketing + message + file）（8106）
```

**服务-端口-数据库映射**：

| 服务 | 端口 | 数据库 | 说明 |
|---|---|---|---|
| api-gateway | 8000 | 无 | 网关 |
| client-service | 8101 | 无 | 客户端聚合（BFF），纯 Feign 聚合 + 会话，不直接访问数据库 |
| admin-service | 8102 | 无 | 管理端聚合（BFF），纯 Feign 聚合 + RBAC |
| user-service | 8103 | massage_user | 用户与认证（t_user / t_user_address / t_admin_user） |
| technician-service | 8104 | massage_technician | 技师与服务（t_technician / t_technician_location / t_service_category / t_service_item） |
| trade-service | 8105 | massage_trade | 交易（t_order / t_order_fulfill_log / t_dispatch_log / t_commission_record / t_payment_flow / t_review） |
| ops-service | 8106 | massage_ops | 运营（t_agent / t_coupon / t_user_coupon） |

## 二、版本对齐（重要）

| 组件 | 版本 | 说明 |
|---|---|---|
| JDK | 17 | Spring Boot 4 最低要求 |
| Spring Boot | 4.0.0 | 必须与下方两个版本配套 |
| Spring Cloud | 2025.1.0 | 基于 Boot 4 / Framework 7；勿用 2025.0.x（那是配 Boot 3.5） |
| Spring Cloud Alibaba | 2025.1.0.0 | 官方对应关系 2025.1.0.0 ↔ SC 2025.1.0 ↔ Boot 4.0.0 |
| MyBatis-Plus | 3.5.15 | **必须用** `mybatis-plus-spring-boot4-starter`（Boot4 专用，老 starter 不兼容） |
| MySQL 驱动 | BOM 管理 | 由 spring-boot-dependencies 统一管版本 |

## 三、配置中心约定（Nacos）

**公共配置统一放 Nacos**：把 `config/common.yml` 和 `config/route.yml` 复制到 Nacos 配置中心
（dataId 用文件名，group 默认 DEFAULT_GROUP），各服务启动时自动拉取。

- `common.yml`：数据源 / Redis / MyBatis-Plus / Jackson —— **业务服务与聚合服务统一引用**
  （聚合服务无 JDBC/MyBatis 依赖，datasource 配置不生效，仅获得 Jackson 等通用配置）
- `route.yml`：网关 6 条路由（client / admin / user / technician / trade / ops）—— **仅 api-gateway 引用**

各服务 `application.yml` 只保留私有配置（端口、应用名、Nacos 连接、数据库名）：

```yaml
server:
  port: 8103
spring:
  application:
    name: user-service
  config:
    import: optional:nacos:common.yml   # 公共配置
  cloud:
    nacos:
      discovery: { server-addr: 127.0.0.1:8848, namespace: dev }
      config:    { server-addr: 127.0.0.1:8848, namespace: dev }
db:
  name: massage_user                    # 各功能服务指定自己的库名；聚合服务不配置
```

> 注意：`optional:` 前缀表示 Nacos 缺失该配置时服务仍可启动（便于本地调试）；
> 数据库用户名密码默认 `${DB_USERNAME:root}` / `${DB_PASSWORD:root}`，可在 Nacos 配置中覆盖。

**统一接口返回**（`com.massage.common.result.MassageResult<T>`，核心三字段）：

```json
{ "code": 0, "data": { }, "message": "成功" }
```

状态码枚举：`com.massage.common.result.MassageResultCode`（0 成功 / 500 系统异常 / 400 参数错误 / 401 未登录 / 403 无权限 / 404 不存在 / 10xxx 用户域 / 11xxx 技师域 / 12xxx 订单域 / 13xxx 支付域 / 14xxx 派单域 / 15xxx 评价域）。

**健康检查**：所有依赖 massage-web 的服务自动提供 `GET /health`，返回 HTTP 200 + `{"code":0,...}`（由 `MassageWebAutoConfiguration` 自动装配）。

## 三·五、服务 SDK（api 包）规范

**目标**：服务间调用走 Feign 但互不重依赖——每个服务独立一个纯 SDK 包（`*-service-api`），含 **Feign 契约门面接口 + DTO**，自带自动配置，**消费方依赖即用，无需写 `@EnableFeignClients`**；实现方 `XxxFacadeImpl implements XxxFeignFacade`，**契约（路径/签名/DTO）单源，编译期强制对齐**。

**包结构约定**（每个 api 模块根包唯一，杜绝 split package）：

```
user-service-api/
└── com.massage.user.api            ← 模块根包：com.massage.<service>.api
    ├── UserFeignFacade             ← Feign 契约门面（根包，路径全写在接口方法上）
    ├── dto/
    │   └── UserDTO                 ← 对外 DTO（dto 子包）
    └── config/
        └── UserApiAutoConfiguration ← 自动配置（config 子包）
```

**关键规则**：
- `@FeignClient(name="user-service", contextId="userServiceClient")`：name 指向 Nacos 注册的服务名，**contextId 必须唯一**（2025.x 要求）；**不用 path 属性**——接口方法直接写**内部全路径**（如 `@GetMapping("/user/{id}")`，**不带 /api 前缀**：网关 `/api/{service}/**` StripPrefix=2 剥掉 `/api` 与服务名两级，经网关访问形态为 `/api/user-service/user/{id}`，Feign 直连服务走 `/user/{id}`）；
- **实现方 = `XxxFacadeImpl implements XxxFeignFacade`**：标 `@RestController`（否则 MVC 不扫描），类上**不写** `@RequestMapping`，方法上不重复注解——Spring 5.1+ 接口控制器机制从接口继承映射；实现方服务内部该门面即"内部 RPC 出口"，与面向前端/聚合的 Controller 是两个维度；
- 自动配置类：`@AutoConfiguration` + `@EnableFeignClients(basePackages="com.massage.<service>.api")`，扫描范围限定本模块根包；
- `AutoConfiguration.imports`：`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`，内容一行 = 自动配置类全限定名；
- DTO 返回类型引用 `MassageResult<T>`（在 massage-common，api 包依赖 common 即可）；
- 聚合 VO（组合多个服务的 DTO）放**实现方服务内部**（如 `com.massage.trade.facade.OrderWithUserVO`），不进 api 包，避免 api 包互相依赖；
- 实现方服务也依赖自己的 api 包（FacadeImpl implements 接口复用 DTO 做契约），api 不反向依赖实现，无循环；
- **聚合服务（client / admin）依赖全部 4 个功能服务 api 包**，作为消费方聚合数据；功能服务之间如确有调用，同样依赖对方 api 包。

**新增一个服务的 SDK 步骤**：
1. 建模块 `xxx-service-api`（照 user-service-api 的 pom：依赖 massage-common + spring-cloud-starter-openfeign + spring-boot-autoconfigure + lombok）；
2. 根包 `com.massage.xxx.api` 下写 `XxxFeignFacade`（`@FeignClient(name="xxx-service", contextId="xxxServiceClient")`，接口方法用 Spring MVC 注解写全路径，不带 path 属性），`dto/` 放 DTO，`config/` 放 `XxxApiAutoConfiguration`；
3. 写 `META-INF/spring/...AutoConfiguration.imports`（一行全限定名）；
4. 父 pom：`<modules>` 加 `<module>xxx-service-api</module>`，`<dependencyManagement>` 注册内部模块；
5. 实现方服务新建 `XxxFacadeImpl implements XxxFeignFacade`（@RestController，无类级 @RequestMapping，方法 @Override 不重复注解）；
6. 消费方服务 pom 加 `<dependency>` 依赖该 api 包——启动即自动注册 Feign 客户端，无需任何开关。

## 四、聚合服务（BFF）说明

**为什么有聚合层**：各端（C 端用户 / 技师端 / 代理商 / 管理后台）直接调功能服务会导致前端自己拼数据、权限没有承载层。重构后：

```
C端APP / 技师端 / 代理商 ──> client-service（8101）：会话校验（X-User-Id 等请求头）→ Feign 聚合 4 个功能服务
管理后台 ──────────────────> admin-service（8102）：RBAC 角色校验（X-Admin-Role）→ Feign 聚合运营数据
                                    │
                                    └─> user / technician / trade / ops（功能服务，数据与业务）
```

- **权限承载**：C 端/技师端/代理商会话在 client-service；管理端 RBAC 在 admin-service（演示用请求头校验，正式实现走 Redis 会话 + 权限表）；
- **数据聚合**：一个页面一次调用聚合多个功能服务（示例：client-service `GET /client/order/{id}` 一次返回订单+用户+技师+优惠券，经网关 `/api/client-service/client/order/{id}`）；
- **功能服务不直接对外**：数据查询/写操作由聚合服务编排，功能服务只暴露原子能力（调试期保留网关直连路由）。

## 五、启动顺序

1. 启动 MySQL、Redis、Nacos（standalone）
2. 执行 `sql/init.sql` 建库建表（4 库：massage_user / massage_technician / massage_trade / massage_ops）
3. 把 `config/common.yml`、`config/route.yml` 复制到 Nacos 配置中心
4. 编译安装：`mvn clean install -DskipTests`
5. 依次启动：`api-gateway`（8000）→ `client-service` / `admin-service`（8101/8102）→ 4 个功能服务（8103~8106）

单服务调试（以 trade-service 为例）：

```bash
cd trade-service
mvn spring-boot:run
```

验证：

```bash
curl http://localhost:8000/health                          # 网关健康检查
curl http://localhost:8105/health                          # 各服务健康检查
curl http://localhost:8000/api/trade-service/health        # 经网关路由到业务服务
# —— 路径约定：内部接口不含 /api（网关剥掉 /api+服务名），经网关 = /api/{service}/{内部路径} ——
curl http://localhost:8105/order/1/with-user               # Feign 链路（直连）：trade 调 user
curl http://localhost:8000/api/trade-service/order/1/with-user   # 同一链路经网关
curl -H "X-User-Id: 1" http://localhost:8101/client/order/1     # 客户端聚合（直连）：订单+用户+技师+优惠券
curl -H "X-User-Id: 1" http://localhost:8000/api/client-service/client/order/1   # 经网关
curl -H "X-Admin-Role: super_admin" http://localhost:8102/admin/order/1          # 管理端聚合（直连）：RBAC
curl -H "X-Admin-Role: super_admin" http://localhost:8000/api/admin-service/admin/order/1  # 经网关
```

## 六、架构要点

- **BFF 聚合层**：client-service / admin-service 承载会话与权限、编排聚合，功能服务专注领域能力，端侧不再直接面对功能服务；
- **服务粒度按业务域收缩**：13 功能服务 → 4（user / technician / trade / ops），开发、部署、运维成本显著下降；
- **LBS 派单能力在 trade-service**：潮汐流量（夜间爆单）下派单逻辑独立演进（后续可再拆分）；
- **实时坐标不进 MySQL**：Redis Geo 做附近技师检索，MySQL 仅归档轨迹；
- **资金流水独立表**：财务数据可审计对账（t_payment_flow / t_commission_record 在 massage_trade）；
- **跨服务事件走 MQ**（V1.1 引入 RocketMQ）：最终一致性，不使用强分布式事务；
- **ES 仅做检索**（V2.0 引入）：技师/项目/评论双写 + 定时补偿同步；
- **订单分表**（生产期）：`t_order` 按 `user_id` 分表。

## 七、待接入（按 Roadmap 后置）

- RocketMQ：订单事件、派单推送（V1.1）
- ElasticSearch：技师/项目/评论检索（V2.0）
- Sentinel：服务熔断限流（V2.0）
- MinIO：对象存储（V1.1）
- 第三方：微信支付 V3、地图 SDK、虚拟号、人脸核验
