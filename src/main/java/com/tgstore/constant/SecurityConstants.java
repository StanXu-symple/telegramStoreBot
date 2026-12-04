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

    /** Web 前台商城公开 REST API 放行路径通配 */
    public static final String SHOP_API_PATTERN = "/api/shop/**";

    /** Web 前台商城写操作防跨站伪造自定义请求头名 */
    public static final String HEADER_X_REQUESTED_WITH = "X-Requested-With";

    /** Web 前台商城写操作防跨站伪造自定义请求头期望值 */
    public static final String XML_HTTP_REQUEST_VALUE = "XMLHttpRequest";

    /** Web 游客订单查询密码最小长度 */
    public static final int MIN_ORDER_QUERY_PASSWORD_LENGTH = 6;

    /** Web 游客订单查询密码最大长度 */
    public static final int MAX_ORDER_QUERY_PASSWORD_LENGTH = 64;

    /** Web 游客查单密码防爆破限流键前缀 */
    public static final String ORDER_LOOKUP_LOCK_KEY_PREFIX = "web-lookup:";

    /** 默认管理员展示名称 */
    public static final String DEFAULT_ADMIN_DISPLAY_NAME = "系统管理员";

    // ==================== Web 商城防 AI 与防恶意脚本人机验证常量 ====================

    /** PoW 哈希算法标识 */
    public static final String POW_ALGORITHM_SHA256 = "SHA-256";

    /** 服务端挑战签名算法标识 */
    public static final String HMAC_SHA256_ALG = "HmacSHA256";

    /** 正常信誉 IP 的默认 PoW 算力搜索上限（浏览器约 80~200ms 完成） */
    public static final int POW_DEFAULT_MAX_NUMBER = 20_000;

    /** 存在失败记录的可疑 IP 动态提升后的 PoW 算力搜索上限 */
    public static final int POW_ELEVATED_MAX_NUMBER = 180_000;

    /** 单次 PoW 挑战有效秒数（5 分钟） */
    public static final long POW_EXPIRE_SECONDS = 300L;

    /** PoW 随机盐字节长度 */
    public static final int POW_SALT_BYTES = 12;

    /** PoW 一次性防重放挑战 ID 字节长度 */
    public static final int POW_CHALLENGE_ID_BYTES = 12;

    /** 内存中保留的已核销挑战 ID 防重放缓存容量上限 */
    public static final int USED_CHALLENGE_MAX_CACHE = 20_000;

    /** Cloudflare Turnstile 官方服务端验签接口地址 */
    public static final String TURNSTILE_VERIFY_URL = "https://challenges.cloudflare.com/turnstile/v0/siteverify";

    /** Turnstile 服务端验签 HTTP 超时秒数 */
    public static final int TURNSTILE_HTTP_TIMEOUT_SECONDS = 8;

    /** Turnstile 验签表单字段：私钥 */
    public static final String TURNSTILE_PARAM_SECRET = "secret";

    /** Turnstile 验签表单字段：前端令牌 */
    public static final String TURNSTILE_PARAM_RESPONSE = "response";

    /** Turnstile 验签表单字段：客户端真实 IP */
    public static final String TURNSTILE_PARAM_REMOTE_IP = "remoteip";

    /** Turnstile 响应 JSON 字段：验证是否成功 */
    public static final String TURNSTILE_FIELD_SUCCESS = "success";

    /** 表单编码 Content-Type */
    public static final String FORM_URLENCODED_CONTENT_TYPE = "application/x-www-form-urlencoded";

    /** HTTP Content-Type 请求头名称 */
    public static final String HEADER_CONTENT_TYPE = "Content-Type";

    /** PoW 挑战签名拼接分隔符 */
    public static final String POW_SIGNATURE_DELIMITER = "|";

    /** PoW 盐值与求解随机数拼接分隔符 */
    public static final String POW_HASH_DELIMITER = ":";

    /** URL 表单键值连接符 */
    public static final String FORM_KV_SEP = "=";

    /** URL 表单参数分隔符 */
    public static final String FORM_PAIR_SEP = "&";

    /** 默认最小物理交互耗时毫秒数 */
    public static final int DEFAULT_CAPTCHA_MIN_ELAPSED_MS = 250;

    /** 兜底未知客户端 IP 标识 */
    public static final String UNKNOWN_CLIENT_IP = "unknown";

    /** JSON 对象起始字符 */
    public static final char JSON_OBJECT_PREFIX = '{';

    /** 人机验证与蜜罐异常触发时的统一风控计数键 */
    public static final String CAPTCHA_THROTTLE_SUBJECT = "web_captcha_guard";
}
