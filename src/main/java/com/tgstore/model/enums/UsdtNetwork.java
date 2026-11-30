package com.tgstore.model.enums;

/**
 * USDT 收款网络枚举。
 * <p>与 Jk Digital 实测一致：新订单仅提供 BEP20（BSC）、TON、Polygon（MATIC）三网选择。
 * TRC20 为旧版默认网络，仅作兼容保留（旧订单与旧配置仍可解析），不进入网络选择页。
 * BEP20 与 Polygon 为 EVM 链，可共用同一收款地址；TON 使用独立地址。
 * 各网络收款地址由管理后台按网络分别配置。</p>
 */
public enum UsdtNetwork {
    BEP20("BEP20", "BSC"),
    TON("TON", "TON"),
    POLYGON("Polygon", "MATIC"),
    TRC20("TRC20", "TRX");

    /** 网络代码（同时用作订单 pay_currency 后缀，如 USDT-BEP20） */
    private final String code;

    /** 底层链标识 */
    private final String chain;

    UsdtNetwork(String code, String chain) {
        this.code = code;
        this.chain = chain;
    }

    public String getCode() {
        return code;
    }

    public String getChain() {
        return chain;
    }

    /**
     * 按网络代码解析枚举，无法识别时返回默认网络 BEP20。
     *
     * @param code 网络代码（如 BEP20 / TON / Polygon / TRC20，不区分大小写）
     * @return 对应网络
     */
    public static UsdtNetwork fromCode(String code) {
        if (code != null) {
            for (UsdtNetwork network : values()) {
                if (network.code.equalsIgnoreCase(code.trim())) {
                    return network;
                }
            }
        }
        return BEP20;
    }

    /** 新订单网络选择页提供的网络（仅 Jk 实测三网，不含旧版 TRC20） */
    public static final UsdtNetwork[] CHOOSABLE_NETWORKS = {BEP20, TON, POLYGON};
}
