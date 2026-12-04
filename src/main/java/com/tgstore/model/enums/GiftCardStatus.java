package com.tgstore.model.enums;

/**
 * 钱包余额礼品卡状态枚举。
 */
public enum GiftCardStatus {
    /** 未使用可兑换 */
    AVAILABLE("待兑换"),
    /** 已被会员兑换入账 */
    REDEEMED("已兑换"),
    /** 已被管理员作废停用 */
    DISABLED("已作废");

    private final String label;

    GiftCardStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
