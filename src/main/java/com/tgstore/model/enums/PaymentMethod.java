package com.tgstore.model.enums;

public enum PaymentMethod {
    BALANCE("站内余额"),
    USDT("USDT支付"),
    THIRD_PARTY("第三方支付"),
    MANUAL("人工转账");

    private final String label;

    PaymentMethod(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
