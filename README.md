# Telegram Store Bot（Telegram 商城机器人）

基于 **JDK 17 + Spring Boot 3 + SQLite + Thymeleaf + Docker** 实现的 Telegram 商城机器人与管理后台，采用 **Webhook** 模式接入 Telegram Bot，并在管理端提供完整的商品、卡密、订单、用户余额及多支付渠道动态配置能力。

## 核心功能

### 1. Telegram 机器人端（Webhook 模式）
- **欢迎菜单 & 快捷指令**：支持 `/start`、`/shop`、`/orders`、`/profile`、`/recharge`、`/help`、`/cancel`
- **商品浏览与下单**：分类浏览、商品详情（价格/发货方式/实时库存）、快捷或自定义购买数量
- **多支付方式（后台动态开关）**：
  - 站内余额支付（扣款即触发自动发货或进入待人工发货）
  - USDT 支付（按汇率换算、展示收款地址、支持用户提交 TxHash 凭证或自动监听回调 `POST /api/payments/usdt/callback`）
  - 第三方支付网关（兼容标准易支付 MD5 签名下单及 `/api/payments/gateway/notify` 回调）
  - 人工转账（用户提交凭证，管理员后台核对放行）
- **自动/人工双模式发货**：
  - 卡密自动发货：从卡密池原子预占、付款后秒发卡密，超时未支付自动释放库存
  - 人工发货：付款后进入「待发货」队列，管理员在后台填入内容后推送给用户
- **个人中心**：余额查询、在线充值、历史订单与已购卡密回看

### 2. Thymeleaf 管理后台
- **仪表盘**：今日/累计成交额、订单数、待审核/待发货快捷入口、低库存提醒
- **商品与分类管理**：分类排序启停、商品上下架、卡密批量导入与状态追踪
- **订单管理**：按状态筛选、人工确认收款、人工发货、取消并释放库存、退款至用户余额
- **用户与余额管理**：Telegram 用户列表、手工加减款、余额流水账单、封禁/解封
- **Bot 与支付配置**：在线配置 Bot Token、Webhook URL 与 Secret Token，一键调用 `setWebhook` / `getWebhookInfo` / `deleteWebhook`，支持配置 HTTP 代理及所有支付方式参数

## 数据卷目录结构

Docker 启动后将容器内 `/app/data` 映射到宿主机 `./data`：

```text
data/
├── logs/
│   ├── app.log
│   └── error.log
└── sqlite/
    └── store.db
```

## 快速启动

### 方式一：Docker Compose（推荐）

```bash
docker compose up -d --build
```

启动后访问管理后台：`http://localhost:8080/admin`

默认管理员账号密码由环境变量控制（见 `docker-compose.yml`）：
- `ADMIN_USERNAME`（默认 `admin`）
- `ADMIN_PASSWORD`（默认 `admin123`，`docker-compose.yml` 中示例为 `change_me_123`，请务必修改）

### 方式二：本地 Maven 运行

```bash
mvn spring-boot:run
```

## Webhook 接入步骤

1. 为服务配置公网 HTTPS 反向代理（如 Nginx / Caddy），将 `https://your-domain.com` 转发到容器 `8080` 端口。
2. 登录管理后台 → 进入 **Bot 与支付配置**。
3. 填入 `@BotFather` 提供的 **Bot Token** 和公网地址 `https://your-domain.com/api/telegram/webhook`，点击 **保存 Bot 与商城配置**。
4. 点击右上角 **同步注册 Webhook**，即可自动向 Telegram 注册 Webhook 并绑定 `X-Telegram-Bot-Api-Secret-Token` 验签密钥。

## 支付回调接口说明

### USDT 自动监听回调
- **Endpoint**: `POST /api/payments/usdt/callback`
- **Header**: `X-Callback-Secret: <后台配置的 USDT 自动回调密钥>`
- **Body**:
  ```json
  {
    "order_no": "ORD202611271200001234",
    "tx_hash": "your_onchain_tx_hash"
  }
  ```

### 第三方支付异步通知
- **Endpoint**: `GET / POST /api/payments/gateway/notify`
- **参数**: 标准易支付风格参数（`pid`、`out_trade_no`、`trade_no`、`money`、`trade_status`、`sign` 等），按字母序拼接 + 商户密钥做 MD5 验签。

## GitHub Actions CI/CD

项目内置两套自动化流水线：
- **CI 构建与测试**（`.github/workflows/ci.yml`）：在推送到 `main`/`master`/`develop` 或发起 PR 时，自动使用 JDK 17 执行 `mvn -B clean verify`、归档测试报告与 JAR 产物，并验证 `Dockerfile` 构建。
- **Docker 镜像发布**（`.github/workflows/docker-publish.yml`）：推送 `v*.*.*` 版本标签（或手动触发）时，自动构建 `linux/amd64` + `linux/arm64` 多架构镜像并推送至 GitHub Container Registry（`ghcr.io/<owner>/<repo>`）。

## 开发规范与全局记忆

项目根目录的 `AGENTS.md` 记录了本仓库的全局记忆与约束规范，涵盖技术栈边界、全中文注释规范、常量类设计原则及按类型划分的 `*Constants` 职责矩阵。

