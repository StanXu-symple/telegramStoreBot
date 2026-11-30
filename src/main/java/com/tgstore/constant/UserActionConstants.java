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

    /** 工单第一步：等待用户输入工单主题（“这是关于什么的？”） */
    public static final String TICKET_SUBJECT = "TICKET_SUBJECT";

    /** 工单第二步：等待用户用一条消息描述问题（payload 为工单主题） */
    public static final String TICKET_DESCRIPTION = "TICKET_DESCRIPTION";

    /** 等待用户输入工单追问内容（payload 为工单号） */
    public static final String TICKET_FOLLOWUP = "TICKET_FOLLOWUP";

    /** 等待用户输入新分销商 API 密钥的备注名称 */
    public static final String API_KEY_NAME = "API_KEY_NAME";
}
