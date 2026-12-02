package com.tgstore.constant;

/**
 * 挡板支付（测试模式）专用常量类。
 * <p>仅供测试模式使用：所有桩数据均以 TEST- / TEST-STUB- 开头，与真实链上
 * TxHash、真实网关流水号、真实卡密严格区分，绝不进入生产回调路径。</p>
 */
public final class TestStubConstants {

    private TestStubConstants() {
    }

    /** 模拟 TxHash 前缀（USDT 精确金额回调桩数据的交易哈希前缀） */
    public static final String TX_HASH_PREFIX = "TEST-";

    /** 模拟网关交易流水号前缀 */
    public static final String GATEWAY_TRADE_NO_PREFIX = "TEST-GW-";

    /** 模拟人工审核交易流水号前缀 */
    public static final String MANUAL_TRADE_NO_PREFIX = "TEST-MANUAL-";

    /** 模拟卡密前缀：测试订单交付的卡密一律以此开头，绝不消耗真实卡密池 */
    public static final String STUB_CARD_KEY_PREFIX = "TEST-STUB-";

    /** 模拟 TxHash 随机后缀长度（十六进制字符数） */
    public static final int TX_HASH_RANDOM_SUFFIX_LENGTH = 12;

    /** 错误密钥场景故意使用的错误 USDT 回调密钥（必然验签失败） */
    public static final String WRONG_USDT_SECRET_VALUE = "TEST-WRONG-SECRET";

    /** 错误签名场景故意使用的错误网关签名密钥（必然验签失败） */
    public static final String WRONG_GATEWAY_SECRET_VALUE = "TEST-WRONG-GATEWAY-SECRET";

    /** 模拟结果：成功 */
    public static final String OUTCOME_SUCCESS = "SUCCESS";

    /** 模拟结果：被拒绝（验签/金额/去重/状态校验未通过） */
    public static final String OUTCOME_REJECTED = "REJECTED";
}
