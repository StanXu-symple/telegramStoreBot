package com.tgstore.model.enums;

/**
 * 卡密导出后置处理策略枚举（参考 acg-faka 卡密导出选项）。
 * <p>仅对本次导出结果集中处于「可用（AVAILABLE）」状态的卡密执行后置锁定或删除，
 * 已锁定、已预占与已售出的卡密在导出后始终保持原状态不变。</p>
 */
public enum CardExportPostAction {

    /** 仅导出文本文件，不改动数据库中的卡密状态 */
    NONE("仅导出（保持卡密原状态不变）"),

    /** 导出后自动将其中的未售可用卡密置为已锁定，防止线上重复售出 */
    LOCK("导出后自动锁定（冻结本次导出的可用卡密）"),

    /** 导出后自动从库存池移除其中的未售可用卡密，适用于清库转移 */
    DELETE("导出后自动删除（移除本次导出的可用卡密）");

    private final String label;

    CardExportPostAction(String label) {
        this.label = label;
    }

    /**
     * 获取导出后置策略中文说明标签。
     *
     * @return 中文展示标签
     */
    public String getLabel() {
        return label;
    }
}
