package com.tgstore.model.enums;

/**
 * 站内钱包余额变动流水类型枚举。
 */
public enum BalanceLogType {
    /** 在线或人工充值入账 */
    RECHARGE("余额充值"),
    /** 购买商品余额扣款 */
    ORDER_PAY("订单扣款"),
    /** 订单取消或售后退回余额 */
    REFUND("订单退款"),
    /** 后台管理员手动加减款 */
    ADMIN_ADJUST("管理员调账"),
    /** 个人中心兑换礼品卡充入余额 */
    GIFT_CARD("礼品卡兑换");

    private final String label;

    BalanceLogType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
