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

    /** USDT 精确金额匹配回调子路径（按网络+精确金额匹配待支付订单） */
    public static final String USDT_EXACT_MATCH_SUB = "/usdt/exact-match";

    /** USDT 精确金额匹配回调完整路径 */
    public static final String USDT_EXACT_MATCH = PAYMENTS_BASE + USDT_EXACT_MATCH_SUB;

    // ==================== 分销商 API 根路径 ====================

    /** 分销商 API 根路径 */
    public static final String RESELLER_BASE = "/api/reseller/v1";

    /** 分销商 API 文档子路径 */
    public static final String RESELLER_DOCS_SUB = "/docs";

    /** 分销商 API 商品目录子路径 */
    public static final String RESELLER_PRODUCTS_SUB = "/products";

    /** 分销商 API 订单子路径 */
    public static final String RESELLER_ORDERS_SUB = "/orders";

    /** 分销商 API 按订单取发货内容子路径（仅限密钥持有人本人订单） */
    public static final String RESELLER_ORDER_DELIVERY_SUB = "/orders/{orderId}/delivery";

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

    /** 一键导入测试数据子路径 */
    public static final String ADMIN_PRODUCTS_IMPORT_DEMO_SUB = "/products/import-demo";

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

    /** 挡板配置 / 测试支付完整路径 */
    public static final String ADMIN_TEST_PAYMENTS = "/admin/test-payments";

    /** 挡板模拟触发子路径 */
    public static final String TEST_PAYMENTS_SIMULATE_SUB = "/simulate";

    /** 工单管理完整路径 */
    public static final String ADMIN_TICKETS = "/admin/tickets";

    /** 工单详情子路径 */
    public static final String TICKET_DETAIL_SUB = "/{id}";

    /** 工单回复子路径 */
    public static final String TICKET_REPLY_SUB = "/{id}/reply";

    /** 工单关闭子路径 */
    public static final String TICKET_CLOSE_SUB = "/{id}/close";

    /** 公告管理完整路径 */
    public static final String ADMIN_ANNOUNCEMENTS = "/admin/announcements";

    /** 公告保存子路径 */
    public static final String ANNOUNCEMENT_SAVE_SUB = "/save";

    /** 公告删除子路径 */
    public static final String ANNOUNCEMENT_DELETE_SUB = "/{id}/delete";

    /** 公告广播推送子路径 */
    public static final String ANNOUNCEMENT_PUBLISH_SUB = "/{id}/publish";

    /** 商城基础与展示配置保存子路径 */
    public static final String SETTINGS_STORE_SUB = "/store";

    /** 会员与邀请配置保存子路径 */
    public static final String SETTINGS_MEMBERSHIP_SUB = "/membership";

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

    /** 密钥重新生成子路径（仅限 Webhook Secret 与 USDT 回调密钥） */
    public static final String SETTINGS_SECRET_REGENERATE_SUB = "/secrets/regenerate";

    /** 管理员密码修改子路径 */
    public static final String SETTINGS_PASSWORD_SUB = "/password";

    // ==================== Web 前台商城路径 ====================

    /** Web 商城首页根路径 */
    public static final String SHOP_HOME = "/";

    /** Web 商品中心列表页路径 */
    public static final String SHOP_PRODUCTS = "/products";

    /** Web 商品详情页路径 */
    public static final String SHOP_PRODUCT_DETAIL = "/products/{id}";

    /** Web 购物车页路径 */
    public static final String SHOP_CART = "/cart";

    /** Web 加入购物车提交路径 */
    public static final String SHOP_CART_ADD = "/cart/add";

    /** Web 更新购物车商品数量路径 */
    public static final String SHOP_CART_UPDATE = "/cart/update";

    /** Web 移除购物车单项路径 */
    public static final String SHOP_CART_REMOVE = "/cart/remove";

    /** Web 清空购物车路径 */
    public static final String SHOP_CART_CLEAR = "/cart/clear";

    /** Web 订单结算页路径 */
    public static final String SHOP_CHECKOUT = "/checkout";

    /** Web 提交订单并进入支付页路径 */
    public static final String SHOP_CHECKOUT_SUBMIT = "/checkout/submit";

    /** Web 游客订单查询页路径 */
    public static final String SHOP_ORDER_LOOKUP = "/orders/lookup";

    /** Web 订单收银台与提卡详情页路径 */
    public static final String SHOP_ORDER_DETAIL = "/orders/{orderNo}";

    /** Web 订单详情密码解锁验证路径 */
    public static final String SHOP_ORDER_VERIFY = "/orders/{orderNo}/verify";

    /** Web 订单提交转账哈希或付款凭证路径 */
    public static final String SHOP_ORDER_PROOF = "/orders/{orderNo}/proof";

    /** Web 买家主动取消待支付订单路径 */
    public static final String SHOP_ORDER_CANCEL = "/orders/{orderNo}/cancel";

    /** Web 测试模式下一键模拟支付到账路径 */
    public static final String SHOP_ORDER_TEST_SIMULATE = "/orders/{orderNo}/test-simulate";

    /** Web 订单实时状态轻量轮询 JSON 路径 */
    public static final String SHOP_ORDER_STATUS_JSON = "/orders/{orderNo}/status";

    /** Web 商城公告与动态页路径 */
    public static final String SHOP_ANNOUNCEMENTS = "/announcements";

    /** Web 帮助中心与售后说明页路径 */
    public static final String SHOP_ABOUT = "/about";

    // ==================== Spring MVC 重定向前缀与目标 ====================

    /** Spring MVC 重定向前缀 */
    public static final String REDIRECT_PREFIX = "redirect:";

    /** 重定向至 Web 商城首页 */
    public static final String REDIRECT_SHOP_HOME = REDIRECT_PREFIX + SHOP_HOME;

    /** 重定向至 Web 商品中心 */
    public static final String REDIRECT_SHOP_PRODUCTS = REDIRECT_PREFIX + SHOP_PRODUCTS;

    /** 重定向至 Web 商品详情前缀 */
    public static final String REDIRECT_SHOP_PRODUCT_PREFIX = REDIRECT_PREFIX + SHOP_PRODUCTS + "/";

    /** 重定向至 Web 购物车 */
    public static final String REDIRECT_SHOP_CART = REDIRECT_PREFIX + SHOP_CART;

    /** 重定向至 Web 订单结算页格式化模板（参数依次为商品 ID 与购买数量） */
    public static final String REDIRECT_SHOP_CHECKOUT_FMT = REDIRECT_PREFIX + SHOP_CHECKOUT + "?productId=%d&quantity=%d";

    /** 重定向至 Web 订单详情页前缀 */
    public static final String REDIRECT_SHOP_ORDER_PREFIX = REDIRECT_PREFIX + "/orders/";

    /** 重定向至 Web 游客查单页 */
    public static final String REDIRECT_SHOP_ORDER_LOOKUP = REDIRECT_PREFIX + SHOP_ORDER_LOOKUP;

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

    /** 重定向至工单管理 */
    public static final String REDIRECT_TICKETS = REDIRECT_PREFIX + ADMIN_TICKETS;

    /** 重定向至工单详情前缀 */
    public static final String REDIRECT_TICKET_DETAIL_PREFIX = REDIRECT_PREFIX + ADMIN_TICKETS + "/";

    /** 重定向至公告管理 */
    public static final String REDIRECT_ANNOUNCEMENTS = REDIRECT_PREFIX + ADMIN_ANNOUNCEMENTS;
}
