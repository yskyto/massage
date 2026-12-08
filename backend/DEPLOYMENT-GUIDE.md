# 上门服务管理平台 · 部署与安全规范

> 版本：v1.0（2026-09-30）
> 适用范围：所有环境（开发/测试/生产）

## 1. 网络边界（最重要）

**网关（8000）是唯一对外入口**。所有外部流量（前端、客户端、第三方）只能到达网关，功能服务端口**严禁**对外开放。

| 服务 | 端口 | 对外 | 说明 |
|---|---|---|---|
| api-gateway | 8000 | ✅ 是 | 唯一对外入口，统一认证 |
| client-service | 8101 | ❌ 否 | C 端 BFF（待启动） |
| admin-service | 8102 | ❌ 否 | 管理端聚合，Feign 内部调用 |
| user-service | 8103 | ❌ 否 | 功能服务，无 Controller，仅 Facade |
| technician-service | 8104 | ❌ 否 | 功能服务 |
| trade-service | 8105 | ❌ 否 | 功能服务 |
| ops-service | 8106 | ❌ 否 | 功能服务 |
| MySQL / Redis / Nacos | - | ❌ 否 | 仅内网可达 |

**部署要求：**
- 防火墙/安全组只放行 8000；功能服务端口（8101~8106）及中间件端口不得暴露到公网或跨网段
- 服务间调用走服务发现（Nacos）+ Feign，不经过网关；**禁止**将功能服务端口反向代理到公网

## 2. 路由边界（已收口）

网关路由表（Nacos `route.yml`）只保留聚合服务：

- `/api/admin-service/**` → admin-service（管理端）
- `/api/client-service/**` → client-service（C 端 BFF）

功能服务（user/trade/ops/technician）**无对外路由**，抓包调 `/api/user-service/**` 等路径返回 404。新加功能服务时**不得**在 route.yml 增加对外路由。

## 3. 鉴权分层

| 层 | 职责 | 实现 |
|---|---|---|
| 网关（8000） | 认证：登录态校验 | `JwtAuthGlobalFilter`，RS256 公钥验签，白名单=管理端登录 + `/health` |
| admin-service | 授权：权限点 + 数据权限 | `@RequirePerm` 权限点、组织树→可见城市集合数据权限 |
| 功能服务 | 业务实现，不做对外鉴权 | 仅 Feign 内部调用，信任服务发现网络边界 |

## 4. 密钥管理

- **密钥位置**：Nacos 公共配置 `common.yml`（dataId=common.yml，group=DEFAULT_GROUP）
  - `massage.admin.jwt.private-key-base64`（私钥，仅 admin-service 需要）
  - `massage.admin.jwt.public-key-base64`（公钥，网关与 admin-service 共用）
- 两端都从同一公共配置读取，天然一致；代码默认值仅开发兜底
- **生产必须**：生成独立密钥对（RSA 2048）替换；私钥只配给 admin-service 可见的配置；配置中心开启权限管控
- 密钥轮换：切换为 JWKS（多 kid 平滑切换）后再做，当前不阻塞
- `backend/config/jwt-dev/` 为开发密钥，已加入 `.gitignore`，禁止提交

## 5. 健康检查

- 所有服务提供 `/health` 接口（HTTP 200），网关白名单放行
- 部署探活/负载均衡健康检查用 `/health`

## 6. 部署检查清单

- [ ] 防火墙只放行 8000（及运维通道）
- [ ] `common.yml` / `route.yml` 已同步到 Nacos，网关已引用
- [ ] JWT 密钥已替换为生产密钥对（非代码默认值）
- [ ] `backend/config/jwt-dev/` 未进入版本库
- [ ] 各服务启动后 `/health` 均 200
- [ ] 抓包验证：无 token 访问管理端接口 401；访问功能服务路径 404
