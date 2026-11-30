package com.tgstore.model.enums;

/**
 * 发货方式枚举。
 * <p>供应商代发（SUPPLIER）与人工发货共用人工库存计数，发货通知会明确写出
 * “供应商已完成你的订单”，与 Jk Digital 的供应商代发模式一致。</p>
 */
public enum DeliveryType {
    AUTO_CARD("卡密自动发货"),
    MANUAL("人工发货"),
    SUPPLIER("供应商代发"),
    BALANCE_TOPUP("余额充值到账");

    private final String label;

    DeliveryType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
