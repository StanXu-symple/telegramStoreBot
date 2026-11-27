package com.tgstore.model.enums;

public enum BalanceLogType {
    RECHARGE("余额充值"),
    ORDER_PAY("订单扣款"),
    REFUND("订单退款"),
    ADMIN_ADJUST("管理员调账");

    private final String label;

    BalanceLogType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
