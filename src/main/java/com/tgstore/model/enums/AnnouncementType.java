package com.tgstore.model.enums;

/**
 * 公告类型枚举。
 * <p>对应 Jk Digital 公告频道的推送形态：12 小时店铺汇总（新品/补货/断货）、
 * 单品补货、降价与闪购。公告由管理员在后台创建并推送至全部机器人用户。</p>
 */
public enum AnnouncementType {
    GENERAL("公告"),
    NEW("新品上架"),
    RESTOCK("补货"),
    PRICE_DROP("降价"),
    FLASH_SALE("闪购");

    private final String label;

    AnnouncementType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
