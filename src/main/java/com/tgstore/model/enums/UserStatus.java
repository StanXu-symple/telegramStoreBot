package com.tgstore.model.enums;

public enum UserStatus {
    ACTIVE("正常"),
    BANNED("已封禁");

    private final String label;

    UserStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
