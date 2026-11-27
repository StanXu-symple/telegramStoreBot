package com.tgstore.model.enums;

public enum CardKeyStatus {
    AVAILABLE("可用"),
    RESERVED("已预占"),
    SOLD("已售出");

    private final String label;

    CardKeyStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
