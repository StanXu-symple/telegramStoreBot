package com.tgstore.model.enums;

/**
 * 站内工单状态枚举。
 * <p>工单由用户在机器人内通过 /help 两步提问创建，客服在管理后台回复；
 * 用户收到回复后可继续追问，问题解决后由管理员关闭。</p>
 */
public enum TicketStatus {
    OPEN("待处理"),
    REPLIED("客服已回复"),
    CLOSED("已关闭");

    private final String label;

    TicketStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
