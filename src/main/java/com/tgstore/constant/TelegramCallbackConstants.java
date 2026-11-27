package com.tgstore.constant;

/**
 * Telegram Inline Keyboard 回调指令与前缀规范常量类。
 */
public final class TelegramCallbackConstants {

    private TelegramCallbackConstants() {
    }

    /** 回调参数分隔符 */
    public static final String DELIMITER = ":";

    /** 自定义输入选项标识 */
    public static final String OPTION_CUSTOM = "custom";

    // ==================== 固定菜单回调 ====================

    /** 返回主菜单 */
    public static final String MENU_HOME = "menu:home";

    /** 商品分类列表 */
    public static final String MENU_CATEGORIES = "menu:categories";

    /** 个人中心 */
    public static final String MENU_PROFILE = "menu:profile";

    /** 我的订单 */
    public static final String MENU_ORDERS = "menu:orders";

    /** 余额充值 */
    public static final String MENU_RECHARGE = "menu:recharge";

    /** 帮助与客服 */
    public static final String MENU_HELP = "menu:help";

    // ==================== 业务实体回调前缀 ====================

    /** 分类详情前缀（cat:{categoryId}） */
    public static final String PREFIX_CATEGORY = "cat:";

    /** 商品详情前缀（prod:{productId}） */
    public static final String PREFIX_PRODUCT = "prod:";

    /** 选择购买数量前缀（buyqty:{productId}:{qty|custom}） */
    public static final String PREFIX_BUY_QTY = "buyqty:";

    /** 确认支付方式下单前缀（pay:{productId}:{qty}:{paymentMethod}） */
    public static final String PREFIX_PAY = "pay:";

    /** 充值金额选择前缀（topamt:{amount|custom}） */
    public static final String PREFIX_TOPUP_AMOUNT = "topamt:";

    /** 确认充值支付方式前缀（toppay:{amount}:{paymentMethod}） */
    public static final String PREFIX_TOPUP_PAY = "toppay:";

    /** 订单详情/刷新前缀（ord:{orderNo}） */
    public static final String PREFIX_ORDER = "ord:";

    /** 提交付款凭证前缀（proof:{orderNo}） */
    public static final String PREFIX_PROOF = "proof:";

    /** 取消订单前缀（cancel:{orderNo}） */
    public static final String PREFIX_CANCEL = "cancel:";

    /** 快捷充值预设金额 */
    public static final String[] PRESET_RECHARGE_AMOUNTS_ROW1 = {"10", "50", "100"};

    /** 快捷充值预设金额第二行 */
    public static final String[] PRESET_RECHARGE_AMOUNTS_ROW2 = {"200", "500"};

    /** 快捷购买数量预设 */
    public static final int[] PRESET_BUY_QUANTITIES = {1, 2, 3, 5};
}
