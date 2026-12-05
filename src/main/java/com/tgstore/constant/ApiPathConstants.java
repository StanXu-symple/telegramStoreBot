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

    /** 分类数据导出子路径 */
    public static final String ADMIN_CATEGORIES_EXPORT_SUB = "/categories/export";

    /** 分类数据导入子路径 */
    public static final String ADMIN_CATEGORIES_IMPORT_SUB = "/categories/import";

    /** 商品管理子路径 */
    public static final String ADMIN_PRODUCTS_SUB = "/products";

    /** 商品保存子路径 */
    public static final String ADMIN_PRODUCTS_SAVE_SUB = "/products/save";

    /** 商品上下架切换子路径 */
    public static final String ADMIN_PRODUCTS_TOGGLE_SUB = "/products/{id}/toggle";

    /** 卡密管理完整路径 */
    public static final String ADMIN_CARDS = "/admin/cards";

    /** 卡密管理子路径 */
    public static final String ADMIN_CARDS_SUB = "/cards";

    /** 卡密管理批量导入子路径 */
    public static final String CARD_IMPORT_SUB = "/import";

    /** 卡密管理单条编辑子路径 */
    public static final String CARD_EDIT_SUB = "/edit";

    /** 卡密管理单条锁定子路径 */
    public static final String CARD_LOCK_SUB = "/{cardId}/lock";

    /** 卡密管理单条解锁子路径 */
    public static final String CARD_UNLOCK_SUB = "/{cardId}/unlock";

    /** 卡密管理单条删除子路径 */
    public static final String CARD_DELETE_BY_ID_SUB = "/{cardId}/delete";

    /** 卡密管理批量锁定/解锁/删除子路径 */
    public static final String CARD_BATCH_SUB = "/batch";

    /** 卡密管理按条件导出子路径 */
    public static final String CARD_EXPORT_SUB = "/export";

    /** 商品卡密池子路径（兼容跳转至卡密管理页按商品筛选） */
    public static final String ADMIN_PRODUCT_CARDS_SUB = "/products/{id}/cards";

    /** 卡密批量导入子路径（兼容旧版商品维度路径） */
    public static final String ADMIN_PRODUCT_CARDS_IMPORT_SUB = "/products/{id}/cards/import";

    /** 卡密删除子路径（兼容在 /admin 下拼接引用） */
    public static final String ADMIN_CARD_DELETE_SUB = "/cards/{cardId}/delete";

    /** 一键导入测试数据子路径 */
    public static final String ADMIN_PRODUCTS_IMPORT_DEMO_SUB = "/products/import-demo";

    /** 商品与可用卡密数据导出子路径 */
    public static final String ADMIN_PRODUCTS_EXPORT_SUB = "/products/export";

    /** 商品与可用卡密数据导入子路径 */
    public static final String ADMIN_PRODUCTS_IMPORT_SUB = "/products/import";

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

    /** 公告数据导出子路径 */
    public static final String ANNOUNCEMENT_EXPORT_SUB = "/export";

    /** 公告数据导入子路径 */
    public static final String ANNOUNCEMENT_IMPORT_SUB = "/import";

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

    /** SMTP 邮件发信配置保存子路径 */
    public static final String SETTINGS_SMTP_SUB = "/smtp";

    /** SMTP 测试邮件发送子路径 */
    public static final String SETTINGS_SMTP_TEST_SUB = "/smtp/test";

    /** 人机验证防刷配置保存子路径 */
    public static final String SETTINGS_CAPTCHA_SUB = "/captcha";

    /** 售后与客服多渠道配置保存子路径 */
    public static final String SETTINGS_SUPPORT_SUB = "/support";

    /** 管理后台预览客服二维码图片子路径 */
    public static final String SETTINGS_SUPPORT_QRCODE_SUB = "/support/qrcode/{channel}";

    /** 礼品卡管理完整路径 */
    public static final String ADMIN_GIFT_CARDS = "/admin/gift-cards";

    /** 礼品卡批量生成子路径 */
    public static final String GIFT_CARD_GENERATE_SUB = "/generate";

    /** 礼品卡作废停用子路径 */
    public static final String GIFT_CARD_DISABLE_SUB = "/{id}/disable";

    // ==================== Web 前台商城 REST API 路径 ====================

    /** Web 前台商城 REST API 根路径（由容器内商城端口 Nginx 独家反代） */
    public static final String SHOP_API_BASE = "/api/shop";

    /** 商城全局初始化配置子路径 */
    public static final String SHOP_BOOTSTRAP_SUB = "/bootstrap";

    /** 商城首页聚合数据子路径 */
    public static final String SHOP_HOME_SUB = "/home";

    /** 商品中心筛选查询子路径 */
    public static final String SHOP_PRODUCTS_SUB = "/products";

    /** 单个商品详情查询子路径 */
    public static final String SHOP_PRODUCT_DETAIL_SUB = "/products/{id}";

    /** 购物车查询子路径 */
    public static final String SHOP_CART_SUB = "/cart";

    /** 加入购物车子路径 */
    public static final String SHOP_CART_ADD_SUB = "/cart/add";

    /** 更新购物车商品数量子路径 */
    public static final String SHOP_CART_UPDATE_SUB = "/cart/update";

    /** 移除购物车单项子路径 */
    public static final String SHOP_CART_REMOVE_SUB = "/cart/remove";

    /** 清空购物车子路径 */
    public static final String SHOP_CART_CLEAR_SUB = "/cart/clear";

    /** 结算页预览数据子路径 */
    public static final String SHOP_CHECKOUT_SUB = "/checkout";

    /** 提交订单结算子路径 */
    public static final String SHOP_CHECKOUT_SUBMIT_SUB = "/checkout/submit";

    /** 游客历史订单查询子路径 */
    public static final String SHOP_ORDER_LOOKUP_SUB = "/orders/lookup";

    /** 单个订单收银与提卡详情子路径 */
    public static final String SHOP_ORDER_DETAIL_SUB = "/orders/{orderNo}";

    /** 订单详情密码验证解锁子路径 */
    public static final String SHOP_ORDER_VERIFY_SUB = "/orders/{orderNo}/verify";

    /** 订单提交付款凭证或 TxHash 子路径 */
    public static final String SHOP_ORDER_PROOF_SUB = "/orders/{orderNo}/proof";

    /** 买家主动取消未支付订单子路径 */
    public static final String SHOP_ORDER_CANCEL_SUB = "/orders/{orderNo}/cancel";

    /** 测试模式下一键模拟支付到账子路径 */
    public static final String SHOP_ORDER_TEST_SIMULATE_SUB = "/orders/{orderNo}/test-simulate";

    /** 订单状态轻量轮询子路径 */
    public static final String SHOP_ORDER_STATUS_SUB = "/orders/{orderNo}/status";

    /** 商城公开公告列表子路径 */
    public static final String SHOP_ANNOUNCEMENTS_SUB = "/announcements";

    /** 商城公开获取已生效售后客服二维码图片子路径 */
    public static final String SHOP_SUPPORT_QRCODE_SUB = "/support/qrcode/{channel}";

    /** 商城售后客服二维码访问 URL 模板（带文件版本查询参数防旧缓存） */
    public static final String SHOP_SUPPORT_QRCODE_URL_FMT = SHOP_API_BASE + "/support/qrcode/%s?v=%s";

    // ==================== Web 前台会员认证与个人中心子路径 ====================

    /** 获取自托管 PoW 人机验证挑战子路径 */
    public static final String SHOP_CAPTCHA_CHALLENGE_SUB = "/captcha/challenge";

    /** 发送邮箱验证码子路径（注册 / 找回密码） */
    public static final String SHOP_AUTH_SEND_CODE_SUB = "/auth/send-code";

    /** 会员邮箱注册子路径 */
    public static final String SHOP_AUTH_REGISTER_SUB = "/auth/register";

    /** 会员登录子路径 */
    public static final String SHOP_AUTH_LOGIN_SUB = "/auth/login";

    /** 会员退出登录子路径 */
    public static final String SHOP_AUTH_LOGOUT_SUB = "/auth/logout";

    /** 找回并重置密码子路径 */
    public static final String SHOP_AUTH_FORGOT_SUB = "/auth/forgot-password";

    /** 个人中心概览聚合数据子路径 */
    public static final String SHOP_ME_OVERVIEW_SUB = "/me/overview";

    /** 个人中心我的订单（商品订单与余额充值订单）子路径 */
    public static final String SHOP_ME_ORDERS_SUB = "/me/orders";

    /** 个人中心钱包概览与资金明细子路径 */
    public static final String SHOP_ME_WALLET_SUB = "/me/wallet";

    /** 个人中心创建余额充值订单子路径 */
    public static final String SHOP_ME_WALLET_RECHARGE_SUB = "/me/wallet/recharge";

    /** 个人中心推广返利数据子路径 */
    public static final String SHOP_ME_AFFILIATE_SUB = "/me/affiliate";

    /** 个人中心开通推广返利子路径 */
    public static final String SHOP_ME_AFFILIATE_ENABLE_SUB = "/me/affiliate/enable";

    /** 个人中心已兑换礼品卡历史子路径 */
    public static final String SHOP_ME_GIFT_CARDS_SUB = "/me/gift-cards";

    /** 个人中心兑换礼品卡充入余额子路径 */
    public static final String SHOP_ME_GIFT_CARD_REDEEM_SUB = "/me/gift-cards/redeem";

    /** 个人中心安全中心状态与登录日志子路径 */
    public static final String SHOP_ME_SECURITY_SUB = "/me/security";

    /** 个人中心修改登录密码子路径 */
    public static final String SHOP_ME_SECURITY_PASSWORD_SUB = "/me/security/password";

    /** 个人中心生成一次性 Telegram 账号绑定码子路径 */
    public static final String SHOP_ME_SECURITY_TG_BIND_SUB = "/me/security/telegram-bind";

    /** 个人中心 API 对接与密钥列表子路径 */
    public static final String SHOP_ME_API_SUB = "/me/api";

    /** 个人中心开通 API 对接权限子路径 */
    public static final String SHOP_ME_API_ENABLE_SUB = "/me/api/enable";

    /** 个人中心创建 API 密钥子路径 */
    public static final String SHOP_ME_API_KEYS_CREATE_SUB = "/me/api/keys";

    /** 个人中心轮换 API 密钥子路径 */
    public static final String SHOP_ME_API_KEY_ROTATE_SUB = "/me/api/keys/{id}/rotate";

    /** 个人中心停用 API 密钥子路径 */
    public static final String SHOP_ME_API_KEY_REVOKE_SUB = "/me/api/keys/{id}/revoke";

    /** 个人中心售后工单列表与新建子路径 */
    public static final String SHOP_ME_TICKETS_SUB = "/me/tickets";

    /** 个人中心售后工单详情子路径 */
    public static final String SHOP_ME_TICKET_DETAIL_SUB = "/me/tickets/{ticketNo}";

    /** 个人中心售后工单追问回复子路径 */
    public static final String SHOP_ME_TICKET_REPLY_SUB = "/me/tickets/{ticketNo}/reply";

    /** 个人中心售后工单关闭子路径 */
    public static final String SHOP_ME_TICKET_CLOSE_SUB = "/me/tickets/{ticketNo}/close";

    /** 个人中心资料查询与保存子路径 */
    public static final String SHOP_ME_PROFILE_SUB = "/me/profile";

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

    /** 重定向至工单管理 */
    public static final String REDIRECT_TICKETS = REDIRECT_PREFIX + ADMIN_TICKETS;

    /** 重定向至工单详情前缀 */
    public static final String REDIRECT_TICKET_DETAIL_PREFIX = REDIRECT_PREFIX + ADMIN_TICKETS + "/";

    /** 重定向至公告管理 */
    public static final String REDIRECT_ANNOUNCEMENTS = REDIRECT_PREFIX + ADMIN_ANNOUNCEMENTS;

    /** 重定向至礼品卡管理 */
    public static final String REDIRECT_GIFT_CARDS = REDIRECT_PREFIX + ADMIN_GIFT_CARDS;

    /** 重定向至独立卡密管理页 */
    public static final String REDIRECT_CARDS = REDIRECT_PREFIX + ADMIN_CARDS;

    /** 重定向至按指定商品筛选的独立卡密管理页前缀 */
    public static final String REDIRECT_CARDS_WITH_PRODUCT_PREFIX = REDIRECT_CARDS + "?productId=";
}
