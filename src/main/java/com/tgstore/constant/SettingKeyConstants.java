package com.tgstore.constant;

/**
 * 系统配置表（sys_setting）配置键、配置分类与默认值常量类。
 */
public final class SettingKeyConstants {

    private SettingKeyConstants() {
    }

    // ==================== 配置分类 ====================

    /** 商城基础配置分类 */
    public static final String CATEGORY_STORE = "STORE";

    /** Telegram Bot 与 Webhook 配置分类 */
    public static final String CATEGORY_BOT = "BOT";

    /** 支付渠道配置分类 */
    public static final String CATEGORY_PAYMENT = "PAYMENT";

    /** 会员等级配置分类 */
    public static final String CATEGORY_MEMBERSHIP = "MEMBERSHIP";

    /** 邀请返利配置分类 */
    public static final String CATEGORY_INVITE = "INVITE";

    /** 分销商 API 配置分类 */
    public static final String CATEGORY_RESELLER = "RESELLER";

    /** Web 商城邮件发信（SMTP）配置分类 */
    public static final String CATEGORY_SMTP = "SMTP";

    /** Web 商城人机验证防刷配置分类 */
    public static final String CATEGORY_CAPTCHA = "CAPTCHA";

    /** 售后与客服多渠道联系方式配置分类 */
    public static final String CATEGORY_SUPPORT = "SUPPORT";

    // ==================== 商城基础配置键 ====================

    /** 商城名称（机器人与管理后台） */
    public static final String STORE_NAME = "store.name";

    /** Web 前台商城独立品牌名称 */
    public static final String WEB_STORE_NAME = "store.web_name";

    /** 基础计价货币（如 CNY / USD） */
    public static final String STORE_CURRENCY = "store.currency";

    /** 未支付订单自动过期时间（单位：分钟） */
    public static final String STORE_ORDER_EXPIRE_MINUTES = "store.order_expire_minutes";

    // ==================== Telegram Bot 与 Webhook 配置键 ====================

    /** Telegram Bot Token */
    public static final String BOT_TOKEN = "bot.token";

    /** 机器人用户名（不含 @） */
    public static final String BOT_USERNAME = "bot.username";

    /** 公网 HTTPS Webhook 地址 */
    public static final String BOT_WEBHOOK_URL = "bot.webhook_url";

    /** Webhook 校验密钥 */
    public static final String BOT_WEBHOOK_SECRET = "bot.webhook_secret";

    /** /start 欢迎语 */
    public static final String BOT_WELCOME_MESSAGE = "bot.welcome_message";

    /** 帮助说明文案 */
    public static final String BOT_HELP_MESSAGE = "bot.help_message";

    /** 客服联系方式 */
    public static final String BOT_SUPPORT_CONTACT = "bot.support_contact";

    /** 是否启用 HTTP 代理 */
    public static final String BOT_PROXY_ENABLED = "bot.proxy_enabled";

    /** 机器人每秒对外请求上限（Jk 实测为 3 请求/秒） */
    public static final String BOT_RATE_LIMIT_PER_SECOND = "bot.rate_limit_per_second";

    /** 公告频道用户名（可填，如 @allAiTools_claude_gpt，用于展示） */
    public static final String BOT_ANNOUNCE_CHANNEL = "bot.announce_channel";

    /** Telegram 分类列表每行展示按钮列数（1 / 2 / 3） */
    public static final String BOT_CATEGORY_COLUMNS = "bot.category_columns";

    /** HTTP 代理主机 */
    public static final String BOT_PROXY_HOST = "bot.proxy_host";

    /** HTTP 代理端口 */
    public static final String BOT_PROXY_PORT = "bot.proxy_port";

    // ==================== 支付渠道配置键 ====================

    /** 是否启用站内余额支付 */
    public static final String PAY_BALANCE_ENABLED = "pay.balance.enabled";

    /** 是否启用 USDT 支付 */
    public static final String PAY_USDT_ENABLED = "pay.usdt.enabled";

    /** USDT 收款网络 */
    public static final String PAY_USDT_NETWORK = "pay.usdt.network";

    /** USDT 收款地址（旧版单地址，保留作兜底） */
    public static final String PAY_USDT_ADDRESS = "pay.usdt.address";

    /** USDT BEP20（BSC）收款地址 */
    public static final String PAY_USDT_ADDRESS_BEP20 = "pay.usdt.address.bep20";

    /** USDT TON 收款地址 */
    public static final String PAY_USDT_ADDRESS_TON = "pay.usdt.address.ton";

    /** USDT Polygon（MATIC）收款地址 */
    public static final String PAY_USDT_ADDRESS_POLYGON = "pay.usdt.address.polygon";

    /** USDT 精确金额订单过期时间（单位：分钟，Jk 实测 15 分钟） */
    public static final String PAY_USDT_EXPIRE_MINUTES = "pay.usdt.expire_minutes";

    /** USDT 精确金额识别后缀（默认 0.0001，每单递增避免冲突） */
    public static final String PAY_USDT_EXACT_SUFFIX = "pay.usdt.exact_suffix";

    /** 充值金额下限（基础货币单位，Jk 实测 $0 起） */
    public static final String RECHARGE_MIN_AMOUNT = "recharge.min_amount";

    /** 充值金额上限（基础货币单位，Jk 实测 $500 封顶） */
    public static final String RECHARGE_MAX_AMOUNT = "recharge.max_amount";

    /** 1 基础货币对应 USDT 汇率 */
    public static final String PAY_USDT_RATE = "pay.usdt.rate";

    /** USDT 自动回调密钥 */
    public static final String PAY_USDT_CALLBACK_SECRET = "pay.usdt.callback_secret";

    /** USDT 支付提示语 */
    public static final String PAY_USDT_NOTE = "pay.usdt.note";

    /** 是否启用第三方支付网关 */
    public static final String PAY_GATEWAY_ENABLED = "pay.gateway.enabled";

    /** 第三方支付展示名称 */
    public static final String PAY_GATEWAY_NAME = "pay.gateway.name";

    /** 第三方支付收银台/下单地址 */
    public static final String PAY_GATEWAY_API_URL = "pay.gateway.api_url";

    /** 第三方支付商户号 */
    public static final String PAY_GATEWAY_MERCHANT_ID = "pay.gateway.merchant_id";

    /** 第三方支付签名密钥 */
    public static final String PAY_GATEWAY_SECRET_KEY = "pay.gateway.secret_key";

    /** 第三方支付异步通知地址 */
    public static final String PAY_GATEWAY_NOTIFY_URL = "pay.gateway.notify_url";

    /** 第三方支付同步跳转地址 */
    public static final String PAY_GATEWAY_RETURN_URL = "pay.gateway.return_url";

    /** 是否启用人工转账确认 */
    public static final String PAY_MANUAL_ENABLED = "pay.manual.enabled";

    /** 是否启用测试模式（挡板支付）：开启后机器人才展示「🧪 测试支付」入口；默认关闭 */
    public static final String TEST_MODE_ENABLED = "test.mode.enabled";

    /** 测试模式环境变量覆盖名：设置 TEST_MODE=true 时强制开启，无视后台开关 */
    public static final String ENV_TEST_MODE = "TEST_MODE";

    /** 人工转账展示名称 */
    public static final String PAY_MANUAL_TITLE = "pay.manual.title";

    /** 人工转账说明 */
    public static final String PAY_MANUAL_INSTRUCTIONS = "pay.manual.instructions";

    // ==================== 会员等级配置键 ====================

    /** 升至 Silver 所需累计消费（基础货币单位） */
    public static final String LEVEL_SILVER_MIN_SPEND = "level.silver.min_spend";

    /** 升至 Gold 所需累计消费（基础货币单位） */
    public static final String LEVEL_GOLD_MIN_SPEND = "level.gold.min_spend";

    /** 升至 VIP 所需累计消费（基础货币单位） */
    public static final String LEVEL_VIP_MIN_SPEND = "level.vip.min_spend";

    // ==================== 邀请返利配置键 ====================

    /** 邀请返利比例（小数，如 0.05 表示 5%；默认值为保守估计，待手机核对） */
    public static final String INVITE_COMMISSION_RATE = "invite.commission.rate";

    /** 邀请佣金是否自动发放到余额（默认 false，仅统计不自动入账） */
    public static final String INVITE_COMMISSION_AUTO_CREDIT = "invite.commission.auto_credit";

    /** 邀请页提现/结算说明文案 */
    public static final String INVITE_WITHDRAW_NOTE = "invite.withdraw_note";

    // ==================== 分销商 API 配置键 ====================

    /** 是否启用分销商 API */
    public static final String RESELLER_ENABLED = "reseller.enabled";

    /** 分销商 API 文档地址（占位文档，可填外部文档链接） */
    public static final String RESELLER_DOCS_URL = "reseller.docs_url";

    // ==================== Web 商城可选 SMTP 邮件验证码配置键 ====================

    /** 是否启用 SMTP 邮件验证码（开启后注册与找回密码强制校验邮箱验证码） */
    public static final String SMTP_ENABLED = "smtp.enabled";

    /** SMTP 服务器主机地址（如 smtp.gmail.com / smtp.qq.com） */
    public static final String SMTP_HOST = "smtp.host";

    /** SMTP 服务器端口（如 465 / 587） */
    public static final String SMTP_PORT = "smtp.port";

    /** SMTP 登录账号 */
    public static final String SMTP_USERNAME = "smtp.username";

    /** SMTP 登录授权码/密码（AES-256-GCM 加密存储） */
    public static final String SMTP_PASSWORD = "smtp.password";

    /** 发件人展示邮箱（留空默认取 smtp.username） */
    public static final String SMTP_FROM = "smtp.from";

    /** 是否启用 SMTPS / SSL 加密（端口 465 通常开启，587 走 STARTTLS） */
    public static final String SMTP_SSL_ENABLED = "smtp.ssl_enabled";

    /** 默认 SMTP 端口字符串 */
    public static final String DEFAULT_SMTP_PORT_STR = "465";

    /** SMTP 开关说明 */
    public static final String DESC_SMTP_ENABLED = "是否启用 Web 商城邮箱验证码（SMTP）";

    /** SMTP 主机说明 */
    public static final String DESC_SMTP_HOST = "SMTP 服务器地址";

    /** SMTP 端口说明 */
    public static final String DESC_SMTP_PORT = "SMTP 服务器端口";

    /** SMTP 用户名说明 */
    public static final String DESC_SMTP_USERNAME = "SMTP 登录账号";

    /** SMTP 密码说明 */
    public static final String DESC_SMTP_PASSWORD = "SMTP 授权码或密码";

    /** SMTP 发件人说明 */
    public static final String DESC_SMTP_FROM = "发件人邮箱地址";

    /** SMTP SSL 开关说明 */
    public static final String DESC_SMTP_SSL_ENABLED = "是否启用 SSL 加密连接";

    /** JavaMail 字符集常量 */
    public static final String MAIL_CHARSET_UTF8 = "UTF-8";

    /** JavaMail 属性：启用 SMTP 身份认证 */
    public static final String MAIL_PROP_AUTH = "mail.smtp.auth";

    /** JavaMail 属性：启用 SSL 连接 */
    public static final String MAIL_PROP_SSL_ENABLE = "mail.smtp.ssl.enable";

    /** JavaMail 属性：启用 STARTTLS 升级 */
    public static final String MAIL_PROP_STARTTLS_ENABLE = "mail.smtp.starttls.enable";

    /** JavaMail 属性：连接超时毫秒 */
    public static final String MAIL_PROP_CONN_TIMEOUT = "mail.smtp.connectiontimeout";

    /** JavaMail 属性：读取超时毫秒 */
    public static final String MAIL_PROP_READ_TIMEOUT = "mail.smtp.timeout";

    /** JavaMail 属性：写入超时毫秒 */
    public static final String MAIL_PROP_WRITE_TIMEOUT = "mail.smtp.writetimeout";

    // ==================== Web 商城双模人机验证配置键 ====================

    /** 人机验证模式配置键（POW = 内置自托管工作量证明兜底；TURNSTILE = Cloudflare Turnstile 云端无感验证） */
    public static final String CAPTCHA_MODE = "captcha.mode";

    /** Cloudflare Turnstile 前端站点公钥（Site Key） */
    public static final String CAPTCHA_TURNSTILE_SITE_KEY = "captcha.turnstile.site_key";

    /** Cloudflare Turnstile 后端验签私钥（Secret Key，AES-256-GCM 加密存储） */
    public static final String CAPTCHA_TURNSTILE_SECRET_KEY = "captcha.turnstile.secret_key";

    /** 内置自托管 PoW 挑战签名密钥（自动随机生成并加密存储） */
    public static final String CAPTCHA_HMAC_SECRET = "captcha.hmac_secret";

    /** 内置 PoW 挑战签发到提交的最小物理耗时（毫秒，拦截瞬时自动化脚本） */
    public static final String CAPTCHA_MIN_ELAPSED_MS = "captcha.min_elapsed_ms";

    /** 人机验证模式值：内置自托管流金 PoW 工作量证明 */
    public static final String CAPTCHA_MODE_POW = "POW";

    /** 人机验证模式值：Cloudflare Turnstile 云端无感验证 */
    public static final String CAPTCHA_MODE_TURNSTILE = "TURNSTILE";

    /** 人机验证模式值：显式关闭（仅限受控内部压测，生产默认 POW） */
    public static final String CAPTCHA_MODE_OFF = "OFF";

    /** 默认最小交互耗时字符串（毫秒） */
    public static final String DEFAULT_CAPTCHA_MIN_ELAPSED_MS_STR = "250";

    /** 人机验证模式配置说明 */
    public static final String DESC_CAPTCHA_MODE = "Web 商城人机验证模式（POW / TURNSTILE）";

    /** Turnstile 公钥配置说明 */
    public static final String DESC_CAPTCHA_TURNSTILE_SITE_KEY = "Cloudflare Turnstile Site Key";

    /** Turnstile 私钥配置说明 */
    public static final String DESC_CAPTCHA_TURNSTILE_SECRET_KEY = "Cloudflare Turnstile Secret Key";

    /** PoW 挑战 HMAC 密钥配置说明 */
    public static final String DESC_CAPTCHA_HMAC_SECRET = "内置自托管 PoW 挑战签名密钥";

    /** 最小物理耗时配置说明 */
    public static final String DESC_CAPTCHA_MIN_ELAPSED_MS = "人机验证最小物理交互耗时（毫秒）";

    // ==================== 多渠道售后客服配置键 ====================

    /** 是否启用 QQ 售后联系方式（仅在 Web 前台商城展示） */
    public static final String SUPPORT_QQ_ENABLED = "support.qq.enabled";

    /** QQ 售后联系账号（如 QQ 号或群号，仅在 Web 前台商城展示） */
    public static final String SUPPORT_QQ_ACCOUNT = "support.qq.account";

    /** QQ 售后二维码存储文件名（仅在 Web 前台商城展示） */
    public static final String SUPPORT_QQ_QRCODE = "support.qq.qrcode";

    /** 是否启用微信售后联系方式（仅在 Web 前台商城展示） */
    public static final String SUPPORT_WECHAT_ENABLED = "support.wechat.enabled";

    /** 微信售后联系账号（如微信号，仅在 Web 前台商城展示） */
    public static final String SUPPORT_WECHAT_ACCOUNT = "support.wechat.account";

    /** 微信售后二维码存储文件名（仅在 Web 前台商城展示） */
    public static final String SUPPORT_WECHAT_QRCODE = "support.wechat.qrcode";

    /** 是否启用 Telegram 售后联系方式（Web 前台商城与 Telegram 机器人同步展示） */
    public static final String SUPPORT_TELEGRAM_ENABLED = "support.telegram.enabled";

    /** Telegram 售后联系账号或直链（如 @handle 或 https://t.me/handle） */
    public static final String SUPPORT_TELEGRAM_ACCOUNT = "support.telegram.account";

    /** Telegram 售后二维码存储文件名 */
    public static final String SUPPORT_TELEGRAM_QRCODE = "support.telegram.qrcode";

    /** Web 前台商城售后补充说明（如客服在线时间、质保须知，仅在 Web 商城展示） */
    public static final String SUPPORT_WEB_NOTE = "support.web.note";

    /** QQ 渠道启用开关说明 */
    public static final String DESC_SUPPORT_QQ_ENABLED = "是否启用 QQ 售后联系方式";

    /** QQ 账号说明 */
    public static final String DESC_SUPPORT_QQ_ACCOUNT = "QQ 售后联系账号";

    /** QQ 二维码说明 */
    public static final String DESC_SUPPORT_QQ_QRCODE = "QQ 售后二维码图片文件名";

    /** 微信渠道启用开关说明 */
    public static final String DESC_SUPPORT_WECHAT_ENABLED = "是否启用微信售后联系方式";

    /** 微信账号说明 */
    public static final String DESC_SUPPORT_WECHAT_ACCOUNT = "微信售后联系账号";

    /** 微信二维码说明 */
    public static final String DESC_SUPPORT_WECHAT_QRCODE = "微信售后二维码图片文件名";

    /** Telegram 渠道启用开关说明 */
    public static final String DESC_SUPPORT_TELEGRAM_ENABLED = "是否启用 Telegram 售后联系方式";

    /** Telegram 账号说明 */
    public static final String DESC_SUPPORT_TELEGRAM_ACCOUNT = "Telegram 售后联系账号";

    /** Telegram 二维码说明 */
    public static final String DESC_SUPPORT_TELEGRAM_QRCODE = "Telegram 售后二维码图片文件名";

    /** Web 售后补充说明描述 */
    public static final String DESC_SUPPORT_WEB_NOTE = "Web 前台商城售后补充说明";

    // ==================== 默认配置值 ====================

    /** 默认商城名称 */
    public static final String DEFAULT_STORE_NAME = "Telegram 数字商城";

    /** 默认 Web 前台商城品牌名称 */
    public static final String DEFAULT_WEB_STORE_NAME = "StanStore";

    /** Web 前台商城名称配置项说明 */
    public static final String DESC_WEB_STORE_NAME = "Web 前台商城名称";

    /** 默认基础计价货币（Jk Digital 为 USD；仅影响新安装，已有数据库的 store.currency 不变） */
    public static final String DEFAULT_CURRENCY = "USD";

    /** 默认订单过期分钟数字符串 */
    public static final String DEFAULT_ORDER_EXPIRE_MINUTES_STR = "30";

    /** 默认欢迎语（对齐 Jk Digital 欢迎文案，{name} 为用户名、{support} 为客服联系方式） */
    public static final String DEFAULT_WELCOME_MESSAGE = "Welcome {name}!\n\nThe is the World cheapest shop you can buy and if need any help you can DM {support} the admin and support of this chat";

    /** 默认帮助文案 */
    public static final String DEFAULT_HELP_MESSAGE = "购买指南：\n1. 点击「浏览商品」选择分类与商品\n2. 选择数量与支付方式完成下单\n3. 自动发货商品付款后秒发卡密，人工发货商品由客服处理";

    /** 默认客服文案 */
    public static final String DEFAULT_SUPPORT_CONTACT = "如有问题请联系客服：@your_support_handle";

    /** 默认 USDT 网络 */
    public static final String DEFAULT_USDT_NETWORK = "TRC20";

    /** 默认 USDT 精确金额订单过期分钟数字符串 */
    public static final String DEFAULT_USDT_EXPIRE_MINUTES_STR = "15";

    /** 默认 USDT 精确金额识别后缀字符串 */
    public static final String DEFAULT_USDT_EXACT_SUFFIX_STR = "0.0001";

    /** 默认充值金额下限字符串 */
    public static final String DEFAULT_RECHARGE_MIN_AMOUNT_STR = "0";

    /** 默认充值金额上限字符串 */
    public static final String DEFAULT_RECHARGE_MAX_AMOUNT_STR = "500";

    /** 默认机器人每秒请求上限字符串 */
    public static final String DEFAULT_RATE_LIMIT_PER_SECOND_STR = "3";

    /** Telegram 分类列表默认每行展示列数（推荐 2 列，兼顾紧凑与按钮文案可读性） */
    public static final int DEFAULT_CATEGORY_COLUMNS = 2;

    /** Telegram 分类列表默认每行展示列数字符串 */
    public static final String DEFAULT_CATEGORY_COLUMNS_STR = "2";

    /** Telegram 分类列表允许设置的最小列数 */
    public static final int MIN_CATEGORY_COLUMNS = 1;

    /** Telegram 分类列表允许设置的最大列数 */
    public static final int MAX_CATEGORY_COLUMNS = 3;

    /** 默认 Silver 升级门槛字符串（保守默认值，待手机核对） */
    public static final String DEFAULT_LEVEL_SILVER_MIN_SPEND_STR = "500";

    /** 默认 Gold 升级门槛字符串（保守默认值，待手机核对） */
    public static final String DEFAULT_LEVEL_GOLD_MIN_SPEND_STR = "2000";

    /** 默认 VIP 升级门槛字符串（保守默认值，待手机核对） */
    public static final String DEFAULT_LEVEL_VIP_MIN_SPEND_STR = "10000";

    /** 默认邀请返利比例字符串（保守默认值 5%，待手机核对） */
    public static final String DEFAULT_INVITE_COMMISSION_RATE_STR = "0.05";

    /** 默认邀请提现说明 */
    public static final String DEFAULT_INVITE_WITHDRAW_NOTE = "佣金按被邀请人实付订单累计统计，达到提现条件后请联系客服结算（具体规则以客服说明为准）。";

    /** 默认分销商 API 文档占位地址 */
    public static final String DEFAULT_RESELLER_DOCS_URL = "/api/reseller/v1/docs";

    /** 默认测试模式关闭字符串（挡板支付仅在管理员显式开启后可用） */
    public static final String DEFAULT_TEST_MODE_ENABLED_STR = "false";

    /** 默认 USDT 汇率字符串 */
    public static final String DEFAULT_USDT_RATE_STR = "0.14";

    /** 默认 USDT 提示语 */
    public static final String DEFAULT_USDT_NOTE = "请务必按订单显示的精确金额转账，转账后点击「提交付款凭证」填写 TxHash，或等待自动监听到账。";

    /** 默认第三方支付名称 */
    public static final String DEFAULT_GATEWAY_NAME = "在线支付";

    /** 默认人工转账标题 */
    public static final String DEFAULT_MANUAL_TITLE = "人工转账（支付宝/微信/银行卡）";

    /** 默认人工转账说明 */
    public static final String DEFAULT_MANUAL_INSTRUCTIONS = "请联系客服获取收款码完成转账，转账时请备注订单号，完成后点击下方「提交付款凭证」发送转账单号等待管理员审核。";

    /** 默认代理主机 */
    public static final String DEFAULT_PROXY_HOST = "127.0.0.1";

    /** 默认代理端口字符串 */
    public static final String DEFAULT_PROXY_PORT_STR = "7890";

    /** 布尔真值字面量 */
    public static final String VALUE_TRUE = "true";

    /** 布尔假值字面量 */
    public static final String VALUE_FALSE = "false";

    /** 布尔数值真值字面量 */
    public static final String VALUE_ONE = "1";

    /** 布尔开关真值字面量 */
    public static final String VALUE_ON = "on";

    /** 空字符串字面量 */
    public static final String EMPTY = "";
}
