package com.tgstore.model.enums;

/**
 * 卡密管理页面批量操作动作枚举（参考 acg-faka 卡密管理页工具栏批量动作）。
 */
public enum CardBatchAction {

    /** 批量锁定勾选的未售可用卡密，暂停其对外出售 */
    LOCK("锁定选中"),

    /** 批量解锁勾选的已锁定卡密，恢复其可售状态 */
    UNLOCK("解锁选中"),

    /** 批量删除勾选的未售/已锁定卡密 */
    DELETE("删除选中");

    private final String label;

    CardBatchAction(String label) {
        this.label = label;
    }

    /**
     * 获取批量动作中文标签。
     *
     * @return 中文展示名
     */
    public String getLabel() {
        return label;
    }
}
