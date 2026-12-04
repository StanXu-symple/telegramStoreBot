package com.tgstore.model.enums;

/**
 * Web 前台商城邮箱验证码业务用途枚举。
 */
public enum EmailCodePurpose {
    /** 新用户邮箱注册校验 */
    REGISTER("用户注册验证"),
    /** 忘记密码邮箱重置校验 */
    RESET_PASSWORD("找回密码验证");

    private final String label;

    EmailCodePurpose(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
