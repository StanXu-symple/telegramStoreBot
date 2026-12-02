package com.tgstore.constant;

import java.math.BigDecimal;

/**
 * 订单编号规范、超时与限购阈值、定时任务周期与列表展示上限常量类。
 */
public final class OrderConstants {

    private OrderConstants() {
    }

    /** 商品订单号前缀 */
    public static final String PREFIX_PRODUCT_ORDER = "ORD";

    /** 余额充值订单号前缀 */
    public static final String PREFIX_RECHARGE_ORDER = "TOP";

    /** 余额自动支付内部流水号前缀 */
    public static final String PREFIX_BALANCE_TRADE = "BALANCE-";

    /** USDT 通道计价币种前缀（与网络名拼接，如 USDT-TRC20） */
    public static final String PAY_CURRENCY_USDT_PREFIX = "USDT-";

    /** 订单号时间戳格式 */
    public static final String ORDER_NO_TIME_PATTERN = "yyyyMMddHHmmss";

    /** 面向用户展示的日期时间格式 */
    public static final String DISPLAY_TIME_PATTERN = "yyyy-MM-dd HH:mm:ss";

    /** 订单号随机后缀长度（SecureRandom 字母数字，62^10 组合，见 L4） */
    public static final int ORDER_NO_RANDOM_SUFFIX_LENGTH = 10;

    /** 订单号随机后缀字符集（0-9A-Za-z） */
    public static final String ORDER_NO_RANDOM_ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";

    /** 默认订单超时时间（分钟） */
    public static final int DEFAULT_EXPIRE_MINUTES = 30;

    /** USDT 精确金额订单默认超时时间（分钟，与 Jk Digital 实测 15 分钟一致） */
    public static final int DEFAULT_USDT_EXPIRE_MINUTES = 15;

    /** USDT 精确金额识别后缀步长（每 0.0001 递增，避免同网络同金额冲突） */
    public static final BigDecimal USDT_EXACT_AMOUNT_STEP = new BigDecimal("0.0001");

    /** 充值金额默认下限（基础货币单位，与 Jk 实测 $0 起一致） */
    public static final BigDecimal DEFAULT_RECHARGE_MIN_AMOUNT = BigDecimal.ZERO;

    /** 充值金额默认上限（基础货币单位，与 Jk 实测 $500 封顶一致） */
    public static final BigDecimal DEFAULT_RECHARGE_MAX_AMOUNT = new BigDecimal("500");

    /** 充值金额允许的小数位数（Jk 实测最多 2 位） */
    public static final int RECHARGE_AMOUNT_SCALE = 2;

    /** 允许配置的最小订单超时时间（分钟） */
    public static final int MIN_EXPIRE_MINUTES = 5;

    /** 仪表盘低库存提醒阈值 */
    public static final int LOW_STOCK_THRESHOLD = 5;

    /** 仪表盘最近订单展示条数 */
    public static final int DASHBOARD_RECENT_ORDER_LIMIT = 10;

    /** Telegram 端用户最近订单展示条数 */
    public static final int USER_RECENT_ORDER_LIMIT = 8;

    /** 订单超时关闭定时任务执行间隔（毫秒） */
    public static final long EXPIRE_SCAN_FIXED_DELAY_MS = 60_000L;

    /** 默认最大单次购买数量 */
    public static final int DEFAULT_MAX_QUANTITY = 20;

    /** 单笔充值金额上限 */
    public static final BigDecimal MAX_RECHARGE_AMOUNT = new BigDecimal("100000");

    /** 卡密批量导入换行分隔正则 */
    public static final String LINE_SPLIT_REGEX = "\\r?\\n";

    /** 多条卡密拼接换行符 */
    public static final String NEWLINE = "\n";

    /** 随机密钥字节长度 */
    public static final int SECRET_BYTE_LENGTH = 16;

    /** Telegram 用户无昵称时的默认展示前缀 */
    public static final String TG_USER_FALLBACK_PREFIX = "TG-";
}
