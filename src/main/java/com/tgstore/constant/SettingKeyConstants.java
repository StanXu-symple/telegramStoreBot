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

    // ==================== 商城基础配置键 ====================

    /** 商城名称 */
    public static final String STORE_NAME = "store.name";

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

    /** USDT 收款地址 */
    public static final String PAY_USDT_ADDRESS = "pay.usdt.address";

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

    /** 人工转账展示名称 */
    public static final String PAY_MANUAL_TITLE = "pay.manual.title";

    /** 人工转账说明 */
    public static final String PAY_MANUAL_INSTRUCTIONS = "pay.manual.instructions";

    // ==================== 默认配置值 ====================

    /** 默认商城名称 */
    public static final String DEFAULT_STORE_NAME = "Telegram 数字商城";

    /** 默认基础计价货币 */
    public static final String DEFAULT_CURRENCY = "CNY";

    /** 默认订单过期分钟数字符串 */
    public static final String DEFAULT_ORDER_EXPIRE_MINUTES_STR = "30";

    /** 默认欢迎语 */
    public static final String DEFAULT_WELCOME_MESSAGE = "欢迎来到 Telegram 数字商城！\n\n请点击下方菜单浏览商品、查询订单或充值余额。";

    /** 默认帮助文案 */
    public static final String DEFAULT_HELP_MESSAGE = "购买指南：\n1. 点击「浏览商品」选择分类与商品\n2. 选择数量与支付方式完成下单\n3. 自动发货商品付款后秒发卡密，人工发货商品由客服处理";

    /** 默认客服文案 */
    public static final String DEFAULT_SUPPORT_CONTACT = "如有问题请联系客服：@your_support_handle";

    /** 默认 USDT 网络 */
    public static final String DEFAULT_USDT_NETWORK = "TRC20";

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
