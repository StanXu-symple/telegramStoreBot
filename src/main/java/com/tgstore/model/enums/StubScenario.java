package com.tgstore.model.enums;

/**
 * 挡板支付模拟场景枚举（仅测试模式可用）。
 * <p>每个场景对应一次模拟到账尝试的预期结果：成功场景应完成订单并交付
 * TEST-STUB 卡密，其余场景应被真实回调校验逻辑拒绝，订单保持待支付
 * （过期场景除外：订单先被置为过期，再投递回调）。</p>
 */
public enum StubScenario {

    /** 成功到账：按真实回调结构投递，订单应完成 */
    SUCCESS("SUCCESS", "成功到账"),

    /** 金额不符：投递金额与订单应付不一致，应被拒绝 */
    AMOUNT_MISMATCH("AMOUNT_MISMATCH", "金额不符"),

    /** 订单已过期：先将订单置为过期，再投递回调，应被拒绝 */
    EXPIRED("EXPIRED", "订单已过期"),

    /** 重复 TxHash：复用已被其他订单使用的 TxHash，应被去重拒绝 */
    DUPLICATE_TX_HASH("DUPLICATE_TX_HASH", "重复 TxHash"),

    /** 密钥错误：用错误密钥/签名投递，应被验签拒绝 */
    WRONG_SECRET("WRONG_SECRET", "密钥错误");

    private final String code;
    private final String label;

    StubScenario(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 场景代码（如 SUCCESS，与管理后台表单与机器人回调共用） */
    public String getCode() {
        return code;
    }

    /** 场景中文展示标签 */
    public String getLabel() {
        return label;
    }

    /**
     * 按代码解析模拟场景。
     *
     * @param code 场景代码
     * @return 对应场景枚举
     * @throws IllegalArgumentException 代码未知时抛出
     */
    public static StubScenario fromCode(String code) {
        for (StubScenario scenario : values()) {
            if (scenario.code.equals(code)) {
                return scenario;
            }
        }
        throw new IllegalArgumentException(com.tgstore.constant.MessageConstants.ERR_STUB_SCENARIO_UNKNOWN_PREFIX + code);
    }
}
