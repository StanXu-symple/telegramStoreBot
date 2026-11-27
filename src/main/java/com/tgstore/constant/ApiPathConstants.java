package com.tgstore.constant;

/**
 * 对外接口与后台管理路由路径常量类。
 */
public final class ApiPathConstants {

    private ApiPathConstants() {
    }

    // ==================== 外部接口基础路径 ====================

    /** Telegram 外部接口根路径 */
    public static final String TELEGRAM_BASE = "/api/telegram";

    /** Telegram Webhook 子路径 */
    public static final String TELEGRAM_WEBHOOK_SUB = "/webhook";

    /** Telegram Webhook 完整路径 */
    public static final String TELEGRAM_WEBHOOK = TELEGRAM_BASE + TELEGRAM_WEBHOOK_SUB;

    /** 支付回调根路径 */
    public static final String PAYMENTS_BASE = "/api/payments";

    /** USDT 自动监听回调子路径 */
    public static final String USDT_CALLBACK_SUB = "/usdt/callback";

    /** USDT 自动监听回调完整路径 */
    public static final String USDT_CALLBACK = PAYMENTS_BASE + USDT_CALLBACK_SUB;

    /** 第三方支付网关异步通知子路径 */
    public static final String GATEWAY_NOTIFY_SUB = "/gateway/notify";

    /** 第三方支付网关异步通知完整路径 */
    public static final String GATEWAY_NOTIFY = PAYMENTS_BASE + GATEWAY_NOTIFY_SUB;

    // ==================== 管理后台基础路径 ====================

    /** 管理端根路径 */
    public static final String ADMIN_BASE = "/admin";

    /** 分类管理子路径 */
    public static final String ADMIN_CATEGORIES_SUB = "/categories";

    /** 分类保存子路径 */
    public static final String ADMIN_CATEGORIES_SAVE_SUB = "/categories/save";

    /** 分类删除子路径 */
    public static final String ADMIN_CATEGORIES_DELETE_SUB = "/categories/{id}/delete";

    /** 商品管理子路径 */
    public static final String ADMIN_PRODUCTS_SUB = "/products";

    /** 商品保存子路径 */
    public static final String ADMIN_PRODUCTS_SAVE_SUB = "/products/save";

    /** 商品上下架切换子路径 */
    public static final String ADMIN_PRODUCTS_TOGGLE_SUB = "/products/{id}/toggle";

    /** 商品卡密池子路径 */
    public static final String ADMIN_PRODUCT_CARDS_SUB = "/products/{id}/cards";

    /** 卡密批量导入子路径 */
    public static final String ADMIN_PRODUCT_CARDS_IMPORT_SUB = "/products/{id}/cards/import";

    /** 卡密删除子路径 */
    public static final String ADMIN_CARD_DELETE_SUB = "/cards/{cardId}/delete";

    /** 订单管理完整路径 */
    public static final String ADMIN_ORDERS = "/admin/orders";

    /** 订单详情子路径 */
    public static final String ORDER_DETAIL_SUB = "/{id}";

    /** 订单确认收款子路径 */
    public static final String ORDER_CONFIRM_PAYMENT_SUB = "/{id}/confirm-payment";

    /** 订单人工发货子路径 */
    public static final String ORDER_DELIVER_SUB = "/{id}/deliver";

    /** 订单取消子路径 */
    public static final String ORDER_CANCEL_SUB = "/{id}/cancel";

    /** 订单退款子路径 */
    public static final String ORDER_REFUND_SUB = "/{id}/refund";

    /** 用户管理完整路径 */
    public static final String ADMIN_USERS = "/admin/users";

    /** 用户余额调账子路径 */
    public static final String USER_BALANCE_SUB = "/{id}/balance";

    /** 用户封禁状态切换子路径 */
    public static final String USER_TOGGLE_STATUS_SUB = "/{id}/toggle-status";

    /** 系统配置完整路径 */
    public static final String ADMIN_SETTINGS = "/admin/settings";

    /** Bot 配置保存子路径 */
    public static final String SETTINGS_BOT_SUB = "/bot";

    /** Webhook 同步注册子路径 */
    public static final String SETTINGS_WEBHOOK_SYNC_SUB = "/webhook/sync";

    /** Webhook 解绑子路径 */
    public static final String SETTINGS_WEBHOOK_DELETE_SUB = "/webhook/delete";

    /** Webhook 状态查询子路径 */
    public static final String SETTINGS_WEBHOOK_INFO_SUB = "/webhook/info";

    /** 支付渠道配置保存子路径 */
    public static final String SETTINGS_PAYMENTS_SUB = "/payments";

    /** 管理员密码修改子路径 */
    public static final String SETTINGS_PASSWORD_SUB = "/password";

    // ==================== Spring MVC 重定向前缀与目标 ====================

    /** Spring MVC 重定向前缀 */
    public static final String REDIRECT_PREFIX = "redirect:";

    /** 重定向至仪表盘 */
    public static final String REDIRECT_ADMIN = REDIRECT_PREFIX + ADMIN_BASE;

    /** 重定向至分类管理 */
    public static final String REDIRECT_CATEGORIES = REDIRECT_PREFIX + ADMIN_BASE + ADMIN_CATEGORIES_SUB;

    /** 重定向至商品管理 */
    public static final String REDIRECT_PRODUCTS = REDIRECT_PREFIX + ADMIN_BASE + ADMIN_PRODUCTS_SUB;

    /** 重定向至订单详情前缀 */
    public static final String REDIRECT_ORDER_DETAIL_PREFIX = REDIRECT_PREFIX + ADMIN_ORDERS + "/";

    /** 重定向至商品卡密页前缀 */
    public static final String REDIRECT_PRODUCT_CARDS_PREFIX = REDIRECT_PREFIX + ADMIN_BASE + ADMIN_PRODUCTS_SUB + "/";

    /** 重定向至商品卡密页后缀 */
    public static final String REDIRECT_PRODUCT_CARDS_SUFFIX = "/cards";

    /** 重定向至用户管理 */
    public static final String REDIRECT_USERS = REDIRECT_PREFIX + ADMIN_USERS;

    /** 重定向至系统配置 */
    public static final String REDIRECT_SETTINGS = REDIRECT_PREFIX + ADMIN_SETTINGS;
}
