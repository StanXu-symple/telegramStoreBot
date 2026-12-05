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

    /** 钱包页 */
    public static final String MENU_WALLET = "menu:wallet";

    /** 邀请赚钱页 */
    public static final String MENU_INVITE = "menu:invite";

    /** 我的收藏页 */
    public static final String MENU_FAVORITES = "menu:favorites";

    /** 最新动态页 */
    public static final String MENU_NEWS = "menu:news";

    /** API 权限页 */
    public static final String MENU_API = "menu:api";

    /** 设置页 */
    public static final String MENU_SETTINGS = "menu:settings";

    /** 语言选择页 */
    public static final String MENU_LANGUAGE = "menu:language";

    /** 帮助与客服 */
    public static final String MENU_HELP = "menu:help";

    /** 我的工单列表 */
    public static final String MENU_TICKETS = "menu:tickets";

    /** 新建工单（进入提问第一步） */
    public static final String MENU_TICKET_NEW = "menu:ticket:new";

    /** 查看 Telegram 客服二维码 */
    public static final String MENU_SUPPORT_TG_QR = "menu:support:tgqr";

    // ==================== 业务实体回调前缀 ====================

    /** 收藏切换前缀（fav:{productId}：收藏后再次点击取消收藏） */
    public static final String PREFIX_FAVORITE = "fav:";

    /** 收藏商品详情前缀（favprod:{productId}） */
    public static final String PREFIX_FAVORITE_PRODUCT = "favprod:";

    /** 语言切换前缀（lang:{languageCode}） */
    public static final String PREFIX_LANGUAGE = "lang:";

    /** USDT 网络选择前缀（usdtnet:{network}:{flow}:{refId}，flow 为 prod 或 top） */
    public static final String PREFIX_USDT_NETWORK = "usdtnet:";

    /** USDT 网络选择页触发前缀（usdtchoose:{flow}:{refId}，flow 为 prod 或 top） */
    public static final String PREFIX_USDT_CHOOSE = "usdtchoose:";

    /** 公告详情前缀（news:{announcementId}） */
    public static final String PREFIX_NEWS = "news:";

    /** 生成新的分销商 API 密钥 */
    public static final String ACTION_API_KEY_CREATE = "apikey:create";

    /** 停用分销商 API 密钥前缀（apikey:revoke:{keyId}） */
    public static final String PREFIX_API_KEY_REVOKE = "apikey:revoke:";

    /** 通知开关切换 */
    public static final String ACTION_TOGGLE_NOTIFICATIONS = "settings:notifications";

    /** 工单详情前缀（ticket:{ticketNo}） */
    public static final String PREFIX_TICKET = "ticket:";

    /** 工单追问前缀（ticketreply:{ticketNo}） */
    public static final String PREFIX_TICKET_REPLY = "ticketreply:";

    /** 工单关闭前缀（ticketclose:{ticketNo}） */
    public static final String PREFIX_TICKET_CLOSE = "ticketclose:";

    /** 快捷充值预设金额 */
    public static final String[] PRESET_RECHARGE_AMOUNTS_ROW1 = {"10", "50", "100"};

    /** 快捷充值预设金额第二行 */
    public static final String[] PRESET_RECHARGE_AMOUNTS_ROW2 = {"200", "500"};

    /** 快捷购买数量预设（含批量购买 10 件） */
    public static final int[] PRESET_BUY_QUANTITIES = {1, 2, 3, 5, 10};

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

    /** 测试支付入口前缀（testpay:prod:{productId}:{qty} 或 testpay:top:{amount}，仅测试模式可见） */
    public static final String PREFIX_TEST_PAY = "testpay:";

    /** 测试支付渠道选择前缀（testchannel:{channel}:{flow}，channel 为 USDT/GATEWAY/MANUAL） */
    public static final String PREFIX_TEST_CHANNEL = "testchannel:";

    /** 模拟场景选择前缀（testsim:{orderNo}） */
    public static final String PREFIX_TEST_SIMULATE = "testsim:";

    /** 执行模拟前缀（testrun:{channel}:{scenario}:{orderNo}） */
    public static final String PREFIX_TEST_RUN = "testrun:";
}
