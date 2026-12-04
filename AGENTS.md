# 项目全局记忆与开发规范（Telegram Store Bot）

本文件为 `telegramStoreBot` 项目的全局记忆与强制开发约束，所有后续代码生成、重构、评审与排障必须严格遵循以下规范。

---

## 1. 项目定位与核心目录约定

- **项目定位**：面向 Telegram 机器人与 Web 前台商城的轻量级数字商品商城系统（支持自动卡密发货、人工发货、站内余额、USDT、第三方支付网关、人工转账确认），配备独立端口隔离的 Thymeleaf 管理后台与 Vue 3 前台商城。
- **核心包结构**（根包：`com.tgstore`）：
  - `com.tgstore.config`：启动初始化、SQLite 转换器、Spring Security 鉴权配置
  - `com.tgstore.constant`：按职责划分的 `*Constants` 常量类（新增常量必须按职责矩阵归类）
  - `com.tgstore.controller`：外部回调接口（如支付回调、分销商 API）
  - `com.tgstore.controller.admin`：Thymeleaf 管理端 MVC 控制器
  - `com.tgstore.controller.shop`：Web 前台商城 REST JSON 控制器（`/api/shop/**`）
  - `com.tgstore.model.entity`：JPA 实体类
  - `com.tgstore.model.enums`：领域业务枚举
  - `com.tgstore.repository`：Spring Data JPA 数据访问层
  - `com.tgstore.service`：核心业务逻辑（订单、商品卡密、用户余额、支付签名、系统配置、仪表盘、Web 商城编排）
  - `com.tgstore.telegram`：Telegram Bot API HTTP 客户端、Webhook 入口与菜单交互流转
- **前端工程目录**：
  - `frontend-shop/`：Web 前台商城独立 Vue 3 + Vite 单页应用（构建时打包为纯离线静态产物 `/app/web-shop`，默认自托管 PoW 模式下禁止在运行时加载任何外网 CDN；仅当管理员在后台显式切换至 Cloudflare Turnstile 人机验证模式时按需加载官方验证脚本）。**凡涉及 `frontend-shop/` 的页面新增、组件开发或样式修改，编码前必须先完整阅读 `frontend-shop/DESIGN.md` 与 `frontend-shop/src/styles/gilt.css`，严格遵循流金（Gilt）设计规范**（仅后端或管理后台改动无需加载）。
- **持久化数据卷约束**：
  - 统一通过 `app.data-dir`（环境变量 `APP_DATA_DIR`，容器内固定 `/app/data`）挂载。
  - `${APP_DATA_DIR}/sqlite/store.db`：SQLite 数据库文件（WAL 模式）。
  - `${APP_DATA_DIR}/logs/`：Logback 滚动日志目录（`app.log`、`error.log`）。

---

## 2. 技术栈约束

| 维度 | 强制选型 | 明确禁止 / 注意事项 |
| :--- | :--- | :--- |
| **JDK 版本** | **JDK 17**（LTS） | 禁止使用 JDK 21+ 专属语法/API；保持标准 Java 17 兼容 |
| **后端框架** | **Spring Boot 3.3.x**（Spring Web / Data JPA / Security / Validation / Actuator） | 禁止降级至 Spring Boot 2.x 或混用 `javax.*` 包（必须使用 `jakarta.*`） |
| **构建工具** | **Maven**（`pom.xml`） | 不引入 Gradle；保持纯 Java 实体与构造器注入，避免非必要引入 Lombok 导致注解处理差异 |
| **数据库** | **SQLite**（`org.xerial:sqlite-jdbc` + `hibernate-community-dialects`） | **严禁**擅自引入 MySQL / PostgreSQL / Redis 等外部有状态组件；Hikari 连接池保持单连接（`maximum-pool-size: 1`）并启用 `journal_mode=WAL` 与 `busy_timeout=5000`；表结构由 `src/main/resources/schema.sql` 显式维护，`spring.jpa.hibernate.ddl-auto` 固定为 `none`；`LocalDateTime` 统一经 `LocalDateTimeAttributeConverter` 以 ISO-8601 字符串存储 |
| **Telegram 接入** | **Webhook 模式**（`POST /api/telegram/webhook`） | 必须校验请求头 `X-Telegram-Bot-Api-Secret-Token`（常量时间比较）；Bot Token、Webhook URL、代理设置必须支持在管理后台热更新，禁止写死在代码或要求重启生效 |
| **管理端前端** | **Thymeleaf + 原生静态 CSS**（`static/css/admin.css`） | **禁止**引入外网 CDN（Bootstrap/Tailwind/Google Fonts 等），确保离线/内网环境直接可用；所有管理端 POST 表单必须通过 `th:action` 自动携带 CSRF Token |
| **Web 商城前端** | **Vue 3 + Vite + Vue Router**（`frontend-shop/`） | 构建期编译为纯静态文件由容器内 Nginx 商城独立端口直出，运行时**禁止**依赖任何外网字体/图标 CDN；所有写接口强制携带 `X-Requested-With: XMLHttpRequest`；**所有页面与样式变更必须严格遵循 `frontend-shop/DESIGN.md`（流金 Gilt 主题），禁止引入外部 UI/CSS 框架或硬编码破坏 `html.dark` 暗色模式的色值** |
| **部署与 CI/CD** | **Docker 多阶段构建（Node + Maven + JRE/Nginx） + Docker Compose + GitHub Actions** | 容器镜像基于 `eclipse-temurin:17-jre` 并内嵌双端口 Nginx（端口 A 仅暴露 Vue 商城与 `/api/shop/**`，端口 B 暴露管理后台 `/admin` 与 Webhook/支付回调，内部反代 `127.0.0.1` Spring Boot）；必须声明 `VOLUME ["/app/data"]`；禁止把数据库或日志写到容器临时层 |
| **安全与事务** | 金额统一使用 `BigDecimal`；状态变更与库存/余额操作使用 `@Transactional` | 禁止使用 `double`/`float` 计算金额；对外回调接口（`/api/telegram/webhook`、`/api/payments/**`）必须做签名或密钥验签，禁止裸奔放行；HTML 格式 Telegram 消息必须先做 HTML 转义 |

---

## 3. 全中文注释规范

本项目面向中文团队维护，**所有新增与修改的源码、配置、SQL、文档均须遵守全中文注释规范**：

1. **类级 Javadoc（必填）**：
   - 每个 `public` 类、接口、枚举、`record` 顶部必须编写中文 Javadoc，清晰说明核心职责、业务边界与关键协作关系。
2. **方法级 Javadoc（核心/公开方法必填）**：
   - Service 层、Controller 层、Telegram 交互处理方法、工具类公开方法必须补充中文 Javadoc，说明业务目的、入参约束、返回值含义及可能抛出的业务异常。
   - 简单的 getter/setter 可不写冗余注释，但带业务逻辑的计算方法（如 `getDisplayName()`、`getAvailableStock()`）必须写中文注释。
3. **关键逻辑行内注释（按需必填）**：
   - 涉及**状态机流转、资金扣减/退款、卡密预占/释放、签名验签、并发/幂等处理、SQLite 特殊兼容**的代码块，必须使用中文单行注释 `// ...` 解释**“为什么这样做”**，而不是机械复述代码字面意思。
4. **常量与枚举项注释（必填）**：
   - `*Constants` 中的每个分组与非自解释常量必须配中文注释，说明用途、格式样例或单位（如分钟、秒、货币）。
   - 枚举项必须提供中文展示标签（`label`）及必要的业务语义说明。
5. **配置文件与 SQL 注释**：
   - `schema.sql` 中新增表/索引/字段变更须配中文 `--` 注释；`application.yml`、`Dockerfile`、`docker-compose.yml` 关键配置项使用中文 `#` 注释。
6. **日志与业务异常消息**：
   - 面向用户（Telegram 回复、后台表单校验提示、业务异常文案）一律使用自然、准确的**简体中文**；系统级日志保持中文或清晰结构化信息，禁止打印明文 Bot Token、商户密钥、用户密码等敏感信息。

---

## 4. 常量类设计原则

为避免代码中散落魔法字符串/魔法数字，同时防止出现难以维护的“上帝常量类”，所有常量类必须遵循以下设计原则：

1. **全量硬编码字符串常量化（强制）**：
   - 业务代码、控制器、配置类与 Telegram 交互层中**严禁散落任何硬编码字符串或魔法数字**。
   - 包括但不限于：系统配置 Key 与默认值、HTTP 路由路径与重定向地址、Thymeleaf 视图名与 Model/Flash 属性键、HTTP Header 与请求/响应 JSON 字段名、Telegram 指令/Callback 前缀/API 方法名、多步会话状态码、订单号前缀与时间格式、日期/货币默认值、面向用户的提示文案与业务异常消息，**一律必须定义并引用对应职责域的 `*Constants` 常量类**。
   - 仅允许保留极少数与 JPA 注解字面量强绑定（如 `@Table`/`@Column` 映射列名）或日志格式化占位符本身的结构性文本；若注解字段支持编译期常量表达式，也优先引用 `*Constants`。
2. **按职责域拆分为 `*Constants`**：严禁将所有常量堆砌在一个 `Constants` / `CommonConstants` 中，必须按下方职责矩阵按类型拆分至 `com.tgstore.constant` 包。
3. **工具型不可实例化结构**：
   - 统一声明为 `public final class XxxConstants`；
   - 提供 `private XxxConstants() {}` 私有构造器（防止实例化或继承）；
   - 常量字段统一使用 `public static final`，命名采用全大写下划线风格 `UPPER_SNAKE_CASE`。
4. **常量类与枚举的边界**：
   - **有限集合的领域状态/类型**（需要类型安全、`switch` 穷举或附带中文 `label`，如订单状态、支付方式、发货方式、卡密状态）→ 使用 **`enum`**（`com.tgstore.model.enums`）；
   - **所有字面量字符串与默认数值阈值**（配置键、路由路径、视图名、回调前缀、HTTP Header、提示文案模板、默认阈值）→ 使用 **`*Constants`**（`com.tgstore.constant`）。
5. **禁止包含业务逻辑与可变状态**：`*Constants` 中禁止声明静态可变集合/缓存，禁止编写包含业务副作用的方法（最多仅允许极简不可变常量集合 `List.of(...)` / `Set.of(...)`）。
6. **渐进演进原则**：严禁再保留旧命名（如 `SettingKeys`），所有常量统一收敛至 `com.tgstore.constant.*Constants` 体系。

---

## 5. 按类型划分的 `*Constants` 职责矩阵

所有新增常量均放置在 `com.tgstore.constant` 包下，严格按类型归属：

| 常量类名 | 职责范围 | 典型常量示例 | 禁止混入的内容 | 主要使用层 |
| :--- | :--- | :--- | :--- | :--- |
| **`SettingKeyConstants`** | `sys_setting` 表的系统配置键名、配置分类名与配置项默认值 | `BOT_TOKEN`、`BOT_WEBHOOK_URL`、`PAY_USDT_ADDRESS`、`CATEGORY_BOT`、`DEFAULT_CURRENCY` | 路由路径、Thymeleaf 模板名 | `service`、`controller.admin`、`telegram` |
| **`TelegramCommandConstants`** | Telegram 机器人斜杠指令与指令分隔符 | `CMD_START = "/start"`、`CMD_SHOP = "/shop"`、`CMD_CANCEL = "/cancel"` | Inline Button 的 callback 前缀、业务状态枚举 | `telegram` |
| **`TelegramCallbackConstants`** | Telegram Inline Keyboard 回调指令、前缀与特殊选项标识 | `MENU_HOME = "menu:home"`、`PREFIX_CATEGORY = "cat:"`、`PREFIX_PRODUCT = "prod:"`、`CUSTOM_OPTION = "custom"` | HTTP API 路径、Bot Token 配置键 | `telegram` |
| **`TelegramApiConstants`** | Telegram Bot HTTP API 方法名、请求头、JSON 字段键、解析模式与超时代理默认值 | `HEADER_SECRET_TOKEN`、`METHOD_SEND_MESSAGE`、`FIELD_CHAT_ID`、`PARSE_MODE_HTML` | 商城业务文案、数据库字段名 | `telegram` |
| **`UserActionConstants`** | Telegram 多步交互会话状态码（`tg_user.pending_action`） | `SUBMIT_PROOF = "SUBMIT_PROOF"`、`CUSTOM_QTY = "CUSTOM_QTY"`、`CUSTOM_RECHARGE = "CUSTOM_RECHARGE"` | 订单状态（应使用 `OrderStatus` 枚举） | `telegram`、`service` |
| **`OrderConstants`** | 订单编号前缀、默认超时/限购/充值边界、时间格式、定时任务周期与低库存阈值 | `PREFIX_PRODUCT_ORDER = "ORD"`、`PREFIX_RECHARGE_ORDER = "TOP"`、`DEFAULT_EXPIRE_MINUTES = 30`、`LOW_STOCK_THRESHOLD = 5` | 支付渠道签名算法参数、Telegram 交互前缀 | `service`、`controller.admin` |
| **`PaymentConstants`** | 支付回调 Header、第三方网关参数名、USDT 回调字段、交易成功标识与签名类型 | `HEADER_USDT_CALLBACK_SECRET`、`PARAM_OUT_TRADE_NO`、`PARAM_SIGN`、`SIGN_TYPE_MD5`、`TRADE_STATUS_SUCCESS` | 订单号前缀、管理端页面路径 | `service`、`controller` |
| **`ApiPathConstants`** | 对外 Webhook、支付回调、管理后台路由路径与重定向地址常量 | `TELEGRAM_WEBHOOK`、`USDT_CALLBACK`、`GATEWAY_NOTIFY`、`ADMIN_BASE`、`REDIRECT_ADMIN_ORDERS` | HTML 模板名、业务提示文案 | `controller`、`config` |
| **`AdminViewConstants`** | Thymeleaf 模板逻辑视图名、Model 属性名与 Flash 提示属性键 | `VIEW_DASHBOARD = "admin/dashboard"`、`ATTR_SUCCESS_MESSAGE`、`ATTR_ERROR_MESSAGE`、`ATTR_STORE_NAME` | 支付网关参数名、Telegram 回调前缀 | `controller.admin` |
| **`ShopViewConstants`** | Web 前台商城会话属性键、JSON 响应字段键、货币符号与 1.586:1 金属会员卡面预设 | `SESSION_CART_MAP`、`SESSION_AUTHORIZED_ORDERS`、`CARD_FINISH_CLASSES`、`JSON_OK` | 管理后台路由、数据库加密密钥 | `controller.shop`、`service` |
| **`SecurityConstants`** | 管理员角色名、登录/登出路径、放行路径模式与密码最小长度等安全策略常量 | `ROLE_ADMIN = "ADMIN"`、`MIN_PASSWORD_LENGTH = 6`、`LOGIN_PATH = "/login"`、`API_PATTERN = "/api/**"` | Telegram Webhook 密钥值、支付密钥 | `config`、`service` |
| **`DataDirConstants`** | 本地/Docker 数据卷属性键、默认目录路径与子目录名约定 | `PROP_DATA_DIR = "app.data-dir"`、`DEFAULT_DATA_DIR = "./data"`、`SUBDIR_SQLITE = "sqlite"`、`SUBDIR_LOGS = "logs"` | 业务逻辑常量、网络超时配置 | `config` |
| **`MessageConstants`** | 面向用户的中文提示文案、异常消息、默认备注与 Telegram 交互/通知文本模板 | `ERR_PRODUCT_NOT_FOUND`、`FLASH_PRODUCT_SAVED`、`TG_MENU_CATEGORIES_TITLE`、`REMARK_BALANCE_AUTO_PAY` | HTTP 路由、配置键、协议字段名 | `service`、`controller.admin`、`telegram` |
