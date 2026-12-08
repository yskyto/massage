# massage-frontend — 同城上门服务前端（Vue3 + TypeScript）

> 技术栈：Vue 3.5 + TypeScript + Vite 6 + Vue Router 4 + Pinia 2 + Axios

## 四端结构

前端按业务端划分路由与目录，四端共用一套基础工程：

| 端 | 路由前缀 | 目录 | 说明 |
|---|---|---|---|
| 用户端 H5 | `/user` | `src/views/user/` | 选技师 / 下单 / 订单 / 优惠券 |
| 技师端 | `/technician` | `src/views/technician/` | 接单工作台 / 订单 / 收入 |
| 代理商端 | `/agent` | `src/views/agent/` | 城市工作台 / 技师招募 / 佣金 |
| 平台总后台 | `/admin` | `src/views/admin/` | 运营看板 / 技师 / 订单 / 财务 |

## 命令

```bash
npm install      # 安装依赖
npm run dev      # 本地开发（端口 3000，/api 代理到网关 8000）
npm run build    # 类型检查 + 生产构建（输出 dist/）
npm run preview  # 预览构建产物
```

## 目录说明

```
src/
├── api/            # Axios 封装（request.ts 统一拦截 Result/401）+ 各端 API
├── stores/         # Pinia：全局登录态 / 端身份
├── router/         # 路由（四端懒加载）
├── views/          # 四端页面
├── env.d.ts        # Vue SFC 类型声明
├── main.ts         # 入口
└── App.vue         # 根组件
```

## 与后端对接约定

- 开发环境所有请求走 `/api` 前缀，`vite.config.ts` 已代理到 `http://localhost:8000`（api-gateway）
- 后端统一返回 `{ code, message, data, timestamp }`，`request.ts` 自动解包：`code === 0` 返回 `data`，`code === 401` 跳回首页
- 登录 token 写入 `Authorization: Bearer <token>`
