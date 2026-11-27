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

    /** 订单号随机尾数下限 */
    public static final int ORDER_NO_RANDOM_BASE = 1000;

    /** 订单号随机尾数范围 */
    public static final int ORDER_NO_RANDOM_BOUND = 9000;

    /** 默认订单超时时间（分钟） */
    public static final int DEFAULT_EXPIRE_MINUTES = 30;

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
