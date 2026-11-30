package com.tgstore.constant;

import java.math.BigDecimal;

/**
 * 支付通道协议参数、请求头、签名算法与回调响应常量类。
 */
public final class PaymentConstants {

    private PaymentConstants() {
    }

    /** USDT 自动监听回调密钥请求头 */
    public static final String HEADER_USDT_CALLBACK_SECRET = "X-Callback-Secret";

    /** 默认 USDT 兑换汇率（1 基础货币对应 USDT 数量） */
    public static final BigDecimal DEFAULT_USDT_RATE = new BigDecimal("0.14");

    // ==================== 第三方支付网关标准参数键 ====================

    /** 商户号参数名 */
    public static final String PARAM_PID = "pid";

    /** 商户订单号参数名 */
    public static final String PARAM_OUT_TRADE_NO = "out_trade_no";

    /** 支付渠道外部交易号参数名 */
    public static final String PARAM_TRADE_NO = "trade_no";

    /** 商品名称参数名 */
    public static final String PARAM_NAME = "name";

    /** 支付金额参数名 */
    public static final String PARAM_MONEY = "money";

    /** 异步通知地址参数名 */
    public static final String PARAM_NOTIFY_URL = "notify_url";

    /** 同步跳转地址参数名 */
    public static final String PARAM_RETURN_URL = "return_url";

    /** 签名参数名 */
    public static final String PARAM_SIGN = "sign";

    /** 签名类型参数名 */
    public static final String PARAM_SIGN_TYPE = "sign_type";

    /** 交易状态参数名 */
    public static final String PARAM_TRADE_STATUS = "trade_status";

    // ==================== 签名与交易状态值 ====================

    /** MD5 签名算法名称 */
    public static final String SIGN_TYPE_MD5 = "MD5";

    /** 第三方支付交易成功状态码（标准易支付） */
    public static final String TRADE_STATUS_SUCCESS = "TRADE_SUCCESS";

    /** 第三方支付交易成功通用状态码 */
    public static final String TRADE_STATUS_SUCCESS_ALT = "SUCCESS";

    /** 第三方网关异步通知成功应答 */
    public static final String NOTIFY_RESPONSE_SUCCESS = "success";

    /** 第三方网关异步通知失败应答 */
    public static final String NOTIFY_RESPONSE_FAIL = "fail";

    // ==================== USDT 回调 JSON 字段 ====================

    /** 回调体中的密钥字段 */
    public static final String FIELD_SECRET = "secret";

    /** 回调体中的订单号字段 */
    public static final String FIELD_ORDER_NO = "order_no";

    /** 回调体中的链上交易哈希字段 */
    public static final String FIELD_TX_HASH = "tx_hash";

    /** 精确金额回调体中的网络字段（如 BEP20 / TON / Polygon） */
    public static final String FIELD_NETWORK = "network";

    /** 精确金额回调体中的到账金额字段 */
    public static final String FIELD_AMOUNT = "amount";

    /** 精确金额回调未匹配到订单提示 */
    public static final String ERR_EXACT_MATCH_NOT_FOUND = "no pending usdt order matched";

    /** 精确金额回调缺少网络或金额提示 */
    public static final String ERR_EXACT_MATCH_PARAMS_REQUIRED = "network and amount are required";

    /** 通用布尔响应字段 */
    public static final String FIELD_OK = "ok";

    /** 通用消息响应字段 */
    public static final String FIELD_MESSAGE = "message";

    /** URL 查询参数拼接符 */
    public static final String QUERY_SEP_QUESTION = "?";

    /** URL 参数连接符 */
    public static final String QUERY_SEP_AMP = "&";

    /** 键值等号连接符 */
    public static final String KV_EQUALS = "=";
}
