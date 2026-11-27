package com.tgstore.constant;

/**
 * Telegram 多步交互会话状态码常量类（对应 tg_user.pending_action 字段）。
 */
public final class UserActionConstants {

    private UserActionConstants() {
    }

    /** 等待用户输入付款凭证（payload 为订单号） */
    public static final String SUBMIT_PROOF = "SUBMIT_PROOF";

    /** 等待用户输入自定义购买数量（payload 为商品 ID） */
    public static final String CUSTOM_QTY = "CUSTOM_QTY";

    /** 等待用户输入自定义充值金额 */
    public static final String CUSTOM_RECHARGE = "CUSTOM_RECHARGE";
}
