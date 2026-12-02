# Telegram Store Bot（Telegram 商城机器人）

基于 **JDK 17 + Spring Boot 3 + SQLite + Thymeleaf + Docker** 实现的 Telegram 商城机器人与管理后台，采用 **Webhook** 模式接入 Telegram Bot，并在管理端提供完整的商品、卡密、订单、用户余额及多支付渠道动态配置能力。

## 核心功能

### 1. Telegram 机器人端（Webhook 模式）
- **欢迎菜单 & 快捷指令**：支持 `/start`、`/shop`、`/orders`、`/wallet`、`/account`、`/language`、`/help`、`/paysupport`、`/cancel`（`/profile`、`/recharge` 保留为别名兼容）；未知指令与无待处理输入的普通文本静默忽略，不回复
- **主菜单个人卡片**：会员等级（Bronze/Silver/Gold/VIP）、余额、累计消费、距下一等级还差、四类订单数（全部/待付款/待发货/已完成）、专属邀请链接；九按钮导航：商店、我的订单、钱包、最新动态、邀请赚钱、收藏、帮助、API 权限、设置
- **商品浏览与下单**：分类浏览、商品详情（价格/发货方式/发货形态/保修/时长/实时库存）、快捷或自定义购买数量（含批量 10 件）、低库存“Only N left in stock!”提示
- **多支付方式（后台动态开关）**：
  - 站内余额支付（扣款即触发自动发货或进入待人工发货）
  - USDT 支付（三网自选 BEP20 / TON / Polygon，按精确金额识别付款：应付金额 = 换算金额 + 0.0001 后缀，15 分钟过期，监听方调用 `POST /api/payments/usdt/exact-match` 按（网络，精确金额）自动确认；同时保留用户提交 TxHash 凭证与 `POST /api/payments/usdt/callback` 兼容）
  - 第三方支付网关（兼容标准易支付 MD5 签名下单及 `/api/payments/gateway/notify` 回调）
  - 人工转账（用户提交凭证，管理员后台核对放行）
- **自动/人工/供应商代发三种发货模式**：
  - 卡密自动发货：从卡密池原子预占、付款后秒发卡密，超时未支付自动释放库存
  - 人工发货：付款后进入「待发货」队列，管理员在后台填入内容后推送给用户
  - 供应商代发：与人工发货共用人工库存计数，发货通知明确写出“供应商已完成你的订单”
- **个人中心**：余额查询、在线充值（限额 $0 ~ $500，最多 2 位小数）、历史订单与已购卡密回看
- **邀请赚钱**：专属邀请链接 `https://t.me/<机器人用户名>?start=ref_<用户 Telegram ID>`，邀请人数与预估佣金统计（返利比例后台可配，默认仅统计不自动入账）
- **收藏**：商品详情页收藏/取消收藏，主菜单「收藏」查看收藏列表
- **最新动态**：查看管理员发布的公告（新品/补货/降价/闪购），支持广播推送
- **工单客服**：`/help` 两步提问（主题 → 问题描述）生成工单号（`#` + 8 位大写字母数字），客服在后台回复后经机器人推送，用户可继续追问；`/paysupport` 返回支付问题固定指引
- **多语言**：`/language` 切换 7 种语言（en / ru / zh-Hans / ja / es / it / ur），主菜单按钮提供中英文对照
- **API 权限**：生成/查看/停用分销商 API 密钥（密钥原文仅展示一次，数据库只存 SHA-256 摘要）
- **设置**：语言切换与公告通知开关
- **限速**：对外发送调用按后台配置限速（默认 3 请求/秒，与 Jk Digital 实测一致）

### 2. Thymeleaf 管理后台
- **仪表盘**：今日/累计成交额、订单数、待审核/待发货快捷入口、低库存提醒
- **商品与分类管理**：分类排序启停、商品上下架、卡密批量导入与状态追踪；商品可设发货形态（账号/CDK/Slot/链接/Key/卡密）、保修与时长说明，发货方式新增供应商代发
- **订单管理**：按状态筛选、人工确认收款、人工发货、取消并释放库存、退款至用户余额
- **工单客服**：待处理/已关闭工单列表、往来记录、回复后经机器人推送给用户、关闭工单
- **公告管理**：创建新品/补货/降价/闪购/通用公告，一键广播推送至全部机器人用户（关闭通知的用户跳过）
- **用户与余额管理**：Telegram 用户列表、手工加减款、余额流水账单、封禁/解封
- **Bot 与支付配置**：在线配置 Bot Token、Webhook URL 与 Secret Token，一键调用 `setWebhook` / `getWebhookInfo` / `deleteWebhook`，支持配置 HTTP 代理、机器人限速、公告频道及所有支付方式参数（含 USDT 三网地址、精确金额过期时间与后缀、充值上下限）
- **会员等级与邀请配置**：Silver/Gold/VIP 升级门槛、邀请返利比例与自动发放开关、提现说明、分销商 API 开关与文档地址

## 数据卷目录结构

Docker 启动后将容器内 `/app/data` 映射到宿主机 `${TGSTORE_HOST_DATA_DIR:-./data}`（通过 `kejilion.sh` 首次安装时可交互指定任意宿主机目录，如 `/root/telegramStoreBot`）：

```text
data/
├── logs/
│   ├── app.log
│   └── error.log
└── sqlite/
    └── store.db
```

## 快速启动

### 方式一：`kejilion.sh` 一键脚本部署（生产服务器推荐）

```bash
curl -fsSL -o ~/kejilion.sh https://raw.githubusercontent.com/StanXu-symple/sh/stanxu/kejilion.sh && chmod +x ~/kejilion.sh
bash ~/kejilion.sh telegramStoreBot
```

支持交互式安装、平滑更新、卸载、自动生成管理员随机密码及一键签发 SSL 证书配置 HTTPS 域名反代。完整生产部署、非交互自动化指令与备份运维说明详见 [DEPLOY.md](DEPLOY.md)。

### 方式二：Docker Compose 本地/独立运行

```bash
docker compose up -d --build
```

启动后访问管理后台：`http://localhost:8080/admin`

初始管理员账号密码**必须**通过环境变量设置，没有任何默认值（见 `docker-compose.yml`）：
- `ADMIN_USERNAME`（必填，仅首次建库时使用）
- `ADMIN_PASSWORD`（必填，不少于 12 位且不得为公开默认口令，仅首次建库时使用；未设置时应用拒绝启动）
- `SECRET_ENCRYPTION_KEY`（必填，32 字节 Base64，生成命令 `openssl rand -base64 32`；用于加密库中的 Bot Token、Webhook Secret 与支付密钥，未配置时应用拒绝启动；丢失后已加密密钥无法读取，首次升级前请先备份 `data/`）

首次登录后系统会强制要求修改管理员密码，改密前无法访问其他管理页面。

### 方式三：本地 Maven 运行

```bash
mvn spring-boot:run
```

## 环境变量

| 变量 | 默认值 | 说明 |
| :--- | :--- | :--- |
| `SECRET_ENCRYPTION_KEY` | （无） | 数据库密钥类配置的加密密钥。生成方式：`openssl rand -base64 32`。写入 `.env`（权限 `600`），切勿提交到代码仓库；丢失后已加密的配置将无法解密，须与数据库备份一并妥善保管。 |
| `SEED_DEMO_CATALOGUE` | `false` | 设为 `true` 时，启动时若商品目录为空则写入一份 Jk Digital 风格的演示目录（17 个演示商品，USD 演示价，卡密均为 `TEST-STUB-` 测试数据）。默认关闭，生产环境不播种；关闭开关不会删除已播种的数据，需在后台手动删除。 |
| `ADMIN_USERNAME` / `ADMIN_PASSWORD` | （无，必须设置） | 初始管理员账号密码（仅首次建库时生效；密码不少于 12 位且不得为公开默认口令；未设置时应用拒绝启动。首次登录后强制改密。） |

> [!CAUTION]
> **升级前务必先备份数据库。** 密钥类配置的加密迁移是单向的：新版本写入的加密配置旧版本代码无法读取，回滚旧版本后相关配置将失效。备份方法见 [DEPLOY.md](DEPLOY.md)（第六节第 4 小节，停机整包备份或 `sqlite3 .backup` 热备份；WAL 模式下切勿只复制 `store.db` 单文件）。

**默认计价货币为 USD**（与 Jk Digital 一致）。该默认值仅影响新安装：首次启动时写入 `store.currency=USD`；已有数据库沿用原有设置，可在管理后台 **Bot 与支付配置** 中修改，不会因升级而被改写。

## Webhook 接入步骤

1. 为服务配置公网 HTTPS 反向代理（如 Nginx / Caddy），将 `https://your-domain.com` 转发到容器 `8080` 端口。
2. 登录管理后台 → 进入 **Bot 与支付配置**。
3. 填入 `@BotFather` 提供的 **Bot Token** 和公网地址 `https://your-domain.com/api/telegram/webhook`，点击 **保存 Bot 与商城配置**。
4. 点击右上角 **同步注册 Webhook**，即可自动向 Telegram 注册 Webhook 并绑定 `X-Telegram-Bot-Api-Secret-Token` 验签密钥。

## 支付回调接口说明

### USDT 精确金额回调（推荐）
- **Endpoint**: `POST /api/payments/usdt/exact-match`
- **Header**: `X-Callback-Secret: <后台配置的 USDT 自动回调密钥>`
- **Body**:
  ```json
  {
    "network": "BEP20",
    "amount": "12.0001",
    "tx_hash": "your_onchain_tx_hash"
  }
  ```
- **说明**：监听方收到链上转账后按（网络，精确金额）匹配待支付订单并自动确认；未命中返回 404，不产生状态变更。`network` 取值 `BEP20` / `TON` / `Polygon`（旧版 `TRC20` 订单兼容解析）。

### USDT 自动监听回调（兼容保留）
- **Endpoint**: `POST /api/payments/usdt/callback`
- **Header**: `X-Callback-Secret: <后台配置的 USDT 自动回调密钥>`
- **Body**:
  ```json
  {
    "order_no": "ORD202611271200001234",
    "tx_hash": "your_onchain_tx_hash"
  }
  ```

### 分销商 API（Reseller API）
- **文档占位**: `GET /api/reseller/v1/docs`（完整文档待与 Jk Digital 官方文档核对后补全）
- **鉴权**：请求头 `X-Reseller-Key: <在机器人「API 权限」页生成的密钥>`，缺失或无效返回 401
- **商品目录**: `GET /api/reseller/v1/products`（在售商品、实时库存、发货方式与形态）
- **我的订单**: `GET /api/reseller/v1/orders`
- **余额下单**: `POST /api/reseller/v1/orders`，Body `{"product_id": 1, "quantity": 2}`，从密钥持有人站内余额扣款

### 第三方支付异步通知
- **Endpoint**: `GET / POST /api/payments/gateway/notify`
- **参数**: 标准易支付风格参数（`pid`、`out_trade_no`、`trade_no`、`money`、`trade_status`、`sign` 等），按字母序拼接 + 商户密钥做 MD5 验签。

## GitHub Actions CI/CD

项目内置两套自动化流水线：
- **CI 构建与测试**（`.github/workflows/ci.yml`）：在推送到 `main`/`master`/`develop` 或发起 PR 时，自动使用 JDK 17 执行 `mvn -B clean verify`、归档测试报告与 JAR 产物，并验证 `Dockerfile` 构建。
- **Docker 镜像发布**（`.github/workflows/docker-publish.yml`）：推送 `v*.*.*` 版本标签（或手动触发）时，自动构建 `linux/amd64` + `linux/arm64` 多架构镜像并推送至 GitHub Container Registry（`ghcr.io/<owner>/<repo>`）。

## 待手机核对（Jk 侧未验证项）

以下细节在 Jk Digital 侧未能通过公开渠道验证，本项目按合理推断实现，相关数值一律为管理后台可配置项并给保守默认值，绝未写死成事实；请用手机客户端对照 Jk 机器人核对后在后台调整：
- 会员等级升级门槛：Silver 500 / Gold 2000 / VIP 10000（累计消费，基础货币单位）
- 邀请返利比例：默认 5%，佣金默认仅统计不自动入账；提现/结算规则以邀请页文案与客服说明为准
- 收藏页样式与交互、设置页内容、API Key 申请流程细节
- 商品详情页布局、订单列表筛选与状态文案、钱包页除余额外的交易记录
- 帮助页除工单外的 FAQ 内容
- 分销商 API 官方文档内容（`https://tal.leadxus.org/v1/reseller/docs` 当时无法读取）
- 最新动态 / 邀请赚钱 / 收藏 / 设置四个入口在 Jk 侧的实时状态

## 开发规范与全局记忆

项目根目录的 `AGENTS.md` 记录了本仓库的全局记忆与约束规范，涵盖技术栈边界、全中文注释规范、常量类设计原则及按类型划分的 `*Constants` 职责矩阵。

