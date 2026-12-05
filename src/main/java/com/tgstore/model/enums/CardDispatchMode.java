package com.tgstore.model.enums;

/**
 * 卡密自动出卡顺序枚举（参考 acg-faka 商品发货设置中的自动发卡排序模式）。
 * <p>决定买家完成付款后系统从商品可用卡密库存池中提取卡密的先后策略。</p>
 */
public enum CardDispatchMode {

    /** 先进先出：优先派发最早入库的卡密（默认策略） */
    FIFO("旧卡先发", "先进先出，优先派发最早导入的卡密"),

    /** 随机抽取：从当前未售可用卡密池中随机抽取派发 */
    RANDOM("随机发卡", "从当前可用卡密池中随机抽取派发"),

    /** 后进先出：优先派发最新入库的卡密 */
    LIFO("新卡先发", "后进先出，优先派发最新导入的卡密");

    private final String label;
    private final String description;

    CardDispatchMode(String label, String description) {
        this.label = label;
        this.description = description;
    }

    /**
     * 获取面向后台与界面的中文简短名称。
     *
     * @return 中文展示标签
     */
    public String getLabel() {
        return label;
    }

    /**
     * 获取出卡策略的详细中文业务说明。
     *
     * @return 策略说明文案
     */
    public String getDescription() {
        return description;
    }
}
