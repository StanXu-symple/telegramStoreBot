package com.tgstore.constant;

/**
 * Spring Security 鉴权与管理员安全策略常量类。
 */
public final class SecurityConstants {

    private SecurityConstants() {
    }

    /** 管理员角色名称（不含 ROLE_ 前缀） */
    public static final String ROLE_ADMIN = "ADMIN";

    /** 管理员密码最小长度约束 */
    public static final int MIN_PASSWORD_LENGTH = 12;

    /** 登录失败锁定阈值：同一 IP + 用户名连续失败达到该次数后锁定 */
    public static final int MAX_LOGIN_FAILED_ATTEMPTS = 5;

    /** 登录失败锁定持续时间（分钟） */
    public static final long LOGIN_LOCK_MINUTES = 15;

    /** 登录页面路径 */
    public static final String LOGIN_PATH = "/login";

    /** 登出接口路径 */
    public static final String LOGOUT_PATH = "/logout";

    /** 登出成功跳转路径 */
    public static final String LOGOUT_SUCCESS_URL = "/login?logout";

    /** 外部开放 API 路径通配（忽略 CSRF） */
    public static final String API_PATTERN = "/api/**";

    /** 支付回调路径通配 */
    public static final String PAYMENT_CALLBACK_PATTERN = "/api/payments/**";

    /** 分销商 API 路径通配（使用 X-Reseller-Key 独立鉴权） */
    public static final String RESELLER_API_PATTERN = "/api/reseller/**";

    /** 健康检查放行路径 */
    public static final String ACTUATOR_HEALTH_PATH = "/actuator/health";

    /** 静态样式放行路径通配 */
    public static final String STATIC_CSS_PATTERN = "/css/**";

    /** 静态脚本放行路径通配 */
    public static final String STATIC_JS_PATTERN = "/js/**";

    /** 后台路径通配 */
    public static final String ADMIN_PATTERN = "/admin/**";

    /** 根路径 */
    public static final String ROOT_PATH = "/";

    /** Web 商城商品页放行路径通配 */
    public static final String SHOP_PRODUCTS_PATTERN = "/products/**";

    /** Web 商城购物车放行路径通配 */
    public static final String SHOP_CART_PATTERN = "/cart/**";

    /** Web 商城结算放行路径通配 */
    public static final String SHOP_CHECKOUT_PATTERN = "/checkout/**";

    /** Web 商城订单与游客查单放行路径通配 */
    public static final String SHOP_ORDERS_PATTERN = "/orders/**";

    /** Web 商城公告页放行路径 */
    public static final String SHOP_ANNOUNCEMENTS_PATH = "/announcements";

    /** Web 商城帮助与关于页放行路径 */
    public static final String SHOP_ABOUT_PATH = "/about";

    /** Web 游客订单查询密码最小长度 */
    public static final int MIN_ORDER_QUERY_PASSWORD_LENGTH = 6;

    /** Web 游客订单查询密码最大长度 */
    public static final int MAX_ORDER_QUERY_PASSWORD_LENGTH = 64;

    /** Web 游客查单密码防爆破限流键前缀 */
    public static final String ORDER_LOOKUP_LOCK_KEY_PREFIX = "web-lookup:";

    /** 默认管理员展示名称 */
    public static final String DEFAULT_ADMIN_DISPLAY_NAME = "系统管理员";
}
