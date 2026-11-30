package com.tgstore.model.enums;

/**
 * 商品发货形态枚举。
 * <p>描述一次发货实际交付给用户的物品形态，与发货方式（卡密自动发 / 人工发 /
 * 供应商代发）正交：同一发货方式下，交付物可能是账号、CDK、Slot、链接或 Key。
 * 商品名本身也承载时长、保修与形态信息（与 Jk Digital 的商品命名方式一致）。</p>
 */
public enum ProductForm {
    CARD_KEY("卡密"),
    ACCOUNT("账号"),
    CDK("CDK"),
    SLOT("Slot"),
    LINK("链接"),
    KEY("Key");

    private final String label;

    ProductForm(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
