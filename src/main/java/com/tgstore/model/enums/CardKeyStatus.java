package com.tgstore.model.enums;

/**
 * 商品卡密库存状态枚举（参考 acg-faka 卡密生命周期：可用、已锁定、已预占、已售出）。
 */
public enum CardKeyStatus {
    /** 未售可用，可正常参与自动发卡 */
    AVAILABLE("可用"),
    /** 管理员手动锁定冻结，暂停对外出售，解锁后恢复为可用 */
    LOCKED("已锁定"),
    /** 已被待支付订单临时预占，订单取消或过期后释放回可用 */
    RESERVED("已预占"),
    /** 已随订单完成发货售出 */
    SOLD("已售出");

    private final String label;

    CardKeyStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
