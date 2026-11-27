package com.tgstore.model.enums;

public enum OrderStatus {
    PENDING_PAYMENT("待支付"),
    PENDING_REVIEW("待审核"),
    PAID_WAITING_DELIVERY("已支付待发货"),
    COMPLETED("已完成"),
    CANCELLED("已取消"),
    REFUNDED("已退款"),
    EXPIRED("已过期");

    private final String label;

    OrderStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
