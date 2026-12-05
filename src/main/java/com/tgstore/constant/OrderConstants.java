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

    /** Telegram 端商品详情单条消息展示的商品介绍最大字符长度 */
    public static final int TG_PRODUCT_DESC_MAX_LENGTH = 1600;

    /** Telegram 端公告详情与广播推送单条消息展示的正文最大字符长度 */
    public static final int TG_ANNOUNCEMENT_MAX_LENGTH = 2400;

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

    // ==================== Web 前台商城订单与会话边界常量 ====================

    /** Web 游客自动建档用户的展示名称前缀 */
    public static final String WEB_BUYER_DISPLAY_PREFIX = "Web · ";

    /** Web 游客联系邮箱最大字符长度 */
    public static final int WEB_EMAIL_MAX_LENGTH = 120;

    /** Web 游客下单备注最大字符长度 */
    public static final int WEB_BUYER_NOTE_MAX_LENGTH = 300;

    /** Web 购物车最多允许添加的不同商品种类数 */
    public static final int WEB_CART_MAX_ITEMS = 20;

    /** 当前浏览器会话最多缓存的已授权查看订单号数量 */
    public static final int WEB_SESSION_AUTH_ORDERS_MAX = 50;

    /** Web 首页精选目录最大展示商品数 */
    public static final int WEB_HOME_CATALOG_LIMIT = 12;

    /** Web 首页 Hero 扇形卡组展示卡片张数 */
    public static final int WEB_HERO_FAN_CARD_COUNT = 5;

    /** Web 首页最新动态预览条数 */
    public static final int WEB_HOME_ANNOUNCEMENT_LIMIT = 3;

    /** Web 游客查单单次最多返回的历史订单条数 */
    public static final int WEB_LOOKUP_RESULT_LIMIT = 50;

    /** 基础电子邮箱格式校验正则 */
    public static final String EMAIL_SIMPLE_REGEX = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";

    /** Web 结算页支付选项编码：USDT 指定网络前缀（格式如 USDT:Polygon） */
    public static final String PAY_OPTION_USDT_PREFIX = "USDT:";

    /** Web 结算页支付选项编码：第三方在线网关 */
    public static final String PAY_OPTION_THIRD_PARTY = "THIRD_PARTY";

    /** Web 结算页支付选项编码：人工转账确认 */
    public static final String PAY_OPTION_MANUAL = "MANUAL";

    /** Web 结算页支付选项编码：测试模式挡板模拟支付 */
    public static final String PAY_OPTION_TEST_STUB = "TEST_STUB";

    /** Web 结算页支付选项编码：站内钱包余额全额抵扣 */
    public static final String PAY_OPTION_BALANCE = "BALANCE";

    /** Web 注册会员登录密码最小长度 */
    public static final int WEB_PASSWORD_MIN_LENGTH = 6;

    /** Web 注册会员登录密码最大长度 */
    public static final int WEB_PASSWORD_MAX_LENGTH = 64;

    /** Web 会员昵称最大字符长度 */
    public static final int WEB_NICKNAME_MAX_LENGTH = 40;

    /** Web 邮箱验证码位数 */
    public static final int WEB_EMAIL_CODE_LENGTH = 6;

    /** Web 邮箱验证码有效分钟数 */
    public static final int WEB_EMAIL_CODE_EXPIRE_MINUTES = 10;

    /** Web 同一邮箱重复发送验证码冷却秒数 */
    public static final int WEB_EMAIL_CODE_COOLDOWN_SECONDS = 60;

    /** Web 会员专属推广码长度 */
    public static final int WEB_INVITE_CODE_LENGTH = 8;

    /** Web 会员一次性 Telegram 绑定码长度 */
    public static final int WEB_BIND_CODE_LENGTH = 6;

    /** Web 会员 Telegram 绑定码有效分钟数 */
    public static final int WEB_BIND_CODE_EXPIRE_MINUTES = 10;

    /** 礼品卡卡密固定前缀 */
    public static final String PREFIX_GIFT_CARD = "GIFT-";

    /** 礼品卡卡密无歧义大写字母数字表 */
    public static final String GIFT_CARD_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";

    /** 礼品卡卡密分段数量 */
    public static final int GIFT_CARD_SEGMENTS = 3;

    /** 礼品卡卡密每段字符长度 */
    public static final int GIFT_CARD_SEGMENT_LENGTH = 4;

    /** 礼品卡分段连接符 */
    public static final String GIFT_CARD_SEPARATOR = "-";

    /** 后台单次批量制卡最大张数 */
    public static final int GIFT_CARD_MAX_BATCH_SIZE = 200;

    /** 安全中心最近登录日志最大返回条数 */
    public static final int WEB_LOGIN_LOG_LIMIT = 20;

    /** 个人中心订单列表单次查询上限 */
    public static final int WEB_MEMBER_ORDER_LIMIT = 200;

    /** 个人中心钱包明细单次查询上限 */
    public static final int WEB_BALANCE_LOG_LIMIT = 100;

    /** SMTP 发信与握手连接超时毫秒数 */
    public static final int SMTP_TIMEOUT_MS = 10_000;
}
