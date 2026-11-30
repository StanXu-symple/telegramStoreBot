package com.tgstore.model.enums;

/**
 * 会员等级枚举。
 * <p>等级按用户累计消费（已支付商品订单金额合计）划分，升级门槛由管理后台配置
 * （level.silver.min_spend 等），此处仅保留各等级的中文展示标签与默认门槛。
 * 默认门槛为保守估计值，Jk 侧真实门槛未验证，需用手机客户端核对后在后台调整。</p>
 */
public enum MembershipLevel {
    BRONZE("Bronze 青铜", "0"),
    SILVER("Silver 白银", "500"),
    GOLD("Gold 黄金", "2000"),
    VIP("VIP", "10000");

    private final String label;

    /** 该等级对应的默认最低累计消费（商城基础货币单位） */
    private final String defaultMinSpend;

    MembershipLevel(String label, String defaultMinSpend) {
        this.label = label;
        this.defaultMinSpend = defaultMinSpend;
    }

    public String getLabel() {
        return label;
    }

    public String getDefaultMinSpend() {
        return defaultMinSpend;
    }
}
