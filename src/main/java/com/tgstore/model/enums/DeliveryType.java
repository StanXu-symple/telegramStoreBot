package com.tgstore.model.enums;

public enum DeliveryType {
    AUTO_CARD("卡密自动发货"),
    MANUAL("人工发货"),
    BALANCE_TOPUP("余额充值到账");

    private final String label;

    DeliveryType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
