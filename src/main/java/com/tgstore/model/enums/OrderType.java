package com.tgstore.model.enums;

public enum OrderType {
    PRODUCT("商品购买"),
    RECHARGE("余额充值");

    private final String label;

    OrderType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
