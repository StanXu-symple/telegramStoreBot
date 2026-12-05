package com.tgstore.constant;

import java.util.List;

/**
 * Web 前台商城会话属性键、JSON 协议字段及金属卡面视觉预设常量类。
 */
public final class ShopViewConstants {

    private ShopViewConstants() {
    }

    // ==================== Thymeleaf 逻辑视图名 ====================

    /** 商城首页视图 */
    public static final String VIEW_HOME = "shop/index";

    /** 商品中心列表视图 */
    public static final String VIEW_PRODUCTS = "shop/products";

    /** 商品详情与规格选购视图 */
    public static final String VIEW_PRODUCT_DETAIL = "shop/product-detail";

    /** 购物车视图 */
    public static final String VIEW_CART = "shop/cart";

    /** 订单结算视图 */
    public static final String VIEW_CHECKOUT = "shop/checkout";

    /** 订单收银台与卡密提取详情视图 */
    public static final String VIEW_ORDER_DETAIL = "shop/order-detail";

    /** 游客订单查询视图 */
    public static final String VIEW_ORDER_LOOKUP = "shop/order-lookup";

    /** 商城公告与动态视图 */
    public static final String VIEW_ANNOUNCEMENTS = "shop/announcements";

    /** 帮助中心与售后说明视图 */
    public static final String VIEW_ABOUT = "shop/about";

    // ==================== 公共全局 Model 属性键 ====================

    /** 商城品牌名称 */
    public static final String ATTR_STORE_NAME = "storeName";

    /** 商城计价货币代码 */
    public static final String ATTR_STORE_CURRENCY = "storeCurrency";

    /** 商城货币前置符号（如 ¥ / $） */
    public static final String ATTR_CURRENCY_SYMBOL = "currencySymbol";

    /** 当前请求 URI（顶部与底部导航高亮判断） */
    public static final String ATTR_CURRENT_URI = "currentUri";

    /** 购物车内商品总件数（顶部徽标展示） */
    public static final String ATTR_CART_COUNT = "cartCount";

    /** 机器人公开跳转链接（配置了 bot.username 时展示） */
    public static final String ATTR_BOT_LINK = "botLink";

    /** 客服联系方式说明文案 */
    public static final String ATTR_SUPPORT_CONTACT = "supportContact";

    /** 公告频道展示名称 */
    public static final String ATTR_ANNOUNCE_CHANNEL = "announceChannel";

    /** 帮助说明正文文案 */
    public static final String ATTR_HELP_MESSAGE = "helpMessage";

    /** 欢迎语与店铺简介文案 */
    public static final String ATTR_WELCOME_MESSAGE = "welcomeMessage";

    /** 成功提示 Flash 属性键 */
    public static final String ATTR_SUCCESS_MESSAGE = "successMessage";

    /** 错误提示 Flash 属性键 */
    public static final String ATTR_ERROR_MESSAGE = "errorMessage";

    // ==================== 页面业务 Model 属性键 ====================

    /** 已启用分类列表 */
    public static final String ATTR_CATEGORIES = "categories";

    /** 分类 ID 到分类实体映射 */
    public static final String ATTR_CATEGORY_MAP = "categoryMap";

    /** 分类 ID 到上架商品数映射 */
    public static final String ATTR_CATEGORY_COUNT_MAP = "categoryCountMap";

    /** 全部上架商品总数 */
    public static final String ATTR_TOTAL_PRODUCT_COUNT = "totalProductCount";

    /** 商品卡片视图列表 */
    public static final String ATTR_PRODUCT_CARDS = "productCards";

    /** 首页 Hero 扇形金属卡组列表（固定 5 张） */
    public static final String ATTR_HERO_CARDS = "heroCards";

    /** 首页置顶弹窗公告对象 */
    public static final String ATTR_PINNED_NOTICE = "pinnedNotice";

    /** 公告列表 */
    public static final String ATTR_ANNOUNCEMENTS = "announcements";

    /** 全部公告类型列表 */
    public static final String ATTR_ANNOUNCEMENT_TYPES = "announcementTypes";

    /** 当前选中的分类 ID */
    public static final String ATTR_SELECTED_CATEGORY_ID = "selectedCategoryId";

    /** 当前选中的发货类型筛选码 */
    public static final String ATTR_SELECTED_DELIVERY = "selectedDelivery";

    /** 当前搜索关键词 */
    public static final String ATTR_KEYWORD = "keyword";

    /** 当前选中的公告类型 */
    public static final String ATTR_SELECTED_TYPE = "selectedType";

    /** 单个商品卡片详情视图对象 */
    public static final String ATTR_PRODUCT_CARD = "productCard";

    /** 同分类推荐商品列表 */
    public static final String ATTR_RELATED_PRODUCTS = "relatedProducts";

    /** 购物车条目视图列表 */
    public static final String ATTR_CART_ITEMS = "cartItems";

    /** 购物车商品总金额 */
    public static final String ATTR_CART_TOTAL = "cartTotal";

    /** 结算购买数量 */
    public static final String ATTR_QUANTITY = "quantity";

    /** 结算订单应付小计金额 */
    public static final String ATTR_SUBTOTAL = "subtotal";

    /** 可选 Web 支付渠道卡片列表 */
    public static final String ATTR_PAY_OPTIONS = "payOptions";

    /** 默认选中的支付渠道编码 */
    public static final String ATTR_DEFAULT_PAY_OPTION = "defaultPayOption";

    /** 回填的买家邮箱 */
    public static final String ATTR_PREFILL_EMAIL = "prefillEmail";

    /** 回填的订单号条件 */
    public static final String ATTR_QUERY_ORDER_NO = "queryOrderNo";

    /** 是否已执行过查单提交 */
    public static final String ATTR_SEARCH_EXECUTED = "searchExecuted";

    /** 游客查单匹配的订单摘要列表 */
    public static final String ATTR_MATCHED_ORDERS = "matchedOrders";

    /** 当前查看的订单实体 */
    public static final String ATTR_ORDER = "order";

    /** 当前订单关联的 Web 扩展凭证元数据 */
    public static final String ATTR_ORDER_META = "orderMeta";

    /** 当前会话是否已获得该订单的查看授权 */
    public static final String ATTR_ORDER_AUTHORIZED = "orderAuthorized";

    /** USDT 订单收款地址 */
    public static final String ATTR_USDT_ADDRESS = "usdtAddress";

    /** USDT 订单收款网络名称 */
    public static final String ATTR_USDT_NETWORK_NAME = "usdtNetworkName";

    /** USDT 支付提示语 */
    public static final String ATTR_USDT_NOTE = "usdtNote";

    /** 人工转账收款说明 */
    public static final String ATTR_MANUAL_INSTRUCTIONS = "manualInstructions";

    /** 订单剩余有效秒数（用于前端倒计时） */
    public static final String ATTR_REMAINING_SECONDS = "remainingSeconds";

    /** 测试模式是否开启 */
    public static final String ATTR_TEST_MODE_ENABLED = "testModeEnabled";

    // ==================== HttpSession 会话属性键 ====================

    /** Session 中存储的购物车映射（productId -> quantity） */
    public static final String SESSION_CART_MAP = "WEB_SHOP_CART_MAP";

    /** Session 中已验证通过允许查看卡密的订单号集合 */
    public static final String SESSION_AUTHORIZED_ORDERS = "WEB_SHOP_AUTHORIZED_ORDERS";

    /** Session 中最近一次下单填写的邮箱（方便连续购买自动回填） */
    public static final String SESSION_LAST_BUYER_EMAIL = "WEB_SHOP_LAST_EMAIL";

    /** Session 中已登录的 Web 商城会员账号主键 ID */
    public static final String SESSION_WEB_ACCOUNT_ID = "WEB_SHOP_ACCOUNT_ID";

    /** JSON 字段：未登录需认证标识 */
    public static final String JSON_UNAUTHORIZED = "unauthorized";

    /** JSON 字段：当前登录会员信息对象 */
    public static final String JSON_USER = "user";

    /** JSON 字段：新生成的 API 密钥明文（仅返回一次） */
    public static final String JSON_RAW_KEY = "rawKey";

    /** Web 注册页常用邮箱后缀下拉列表 */
    public static final List<String> EMAIL_COMMON_SUFFIXES = List.of(
            "@gmail.com",
            "@outlook.com",
            "@qq.com",
            "@163.com",
            "@icloud.com",
            "@proton.me"
    );

    /** 支付选项标题：钱包余额全额抵扣 */
    public static final String PAY_TITLE_BALANCE = "钱包余额立即支付";

    /** 支付选项副标题模板：当前可用余额 */
    public static final String PAY_SUBTITLE_BALANCE_FMT = "即时扣款 · 自动秒发卡密（当前可用余额 %s）";

    /** 支付选项徽标：优先抵扣 */
    public static final String PAY_BADGE_BALANCE = "即时到账";

    // ==================== 商品列表筛选参数值 ====================

    /** 发货筛选值：仅自动交付 */
    public static final String DELIVERY_FILTER_AUTO = "AUTO";

    /** 发货筛选值：人工交付与官方代发 */
    public static final String DELIVERY_FILTER_MANUAL = "MANUAL";

    // ==================== 订单状态轮询 JSON 字段键 ====================

    /** JSON 字段：操作成功布尔标识 */
    public static final String JSON_OK = "ok";

    /** JSON 字段：提示或错误消息文本 */
    public static final String JSON_MESSAGE = "message";

    /** JSON 字段：订单编号 */
    public static final String JSON_ORDER_NO = "orderNo";

    /** JSON 字段：日期格式化模式（年-月-日） */
    public static final String DATE_SHORT_PATTERN = "yyyy-MM-dd";

    /** JSON 字段：是否已授权访问状态 */
    public static final String JSON_AUTHORIZED = "authorized";

    /** JSON 字段：订单状态枚举名 */
    public static final String JSON_STATUS = "status";

    /** JSON 字段：订单状态中文标签 */
    public static final String JSON_STATUS_LABEL = "statusLabel";

    /** JSON 字段：是否已完成发货 */
    public static final String JSON_COMPLETED = "completed";

    /** JSON 字段：是否处于终态或已离开待支付 */
    public static final String JSON_TERMINAL_OR_PAID = "terminalOrPaid";

    // ==================== 货币与外部链接格式常量 ====================

    /** 人民币代码 */
    public static final String CURRENCY_CNY = "CNY";

    /** 人民币符号 */
    public static final String SYMBOL_CNY = "¥";

    /** 美元代码 */
    public static final String CURRENCY_USD = "USD";

    /** 美元符号 */
    public static final String SYMBOL_USD = "$";

    /** 欧元代码 */
    public static final String CURRENCY_EUR = "EUR";

    /** 欧元符号 */
    public static final String SYMBOL_EUR = "€";

    /** 英镑代码 */
    public static final String CURRENCY_GBP = "GBP";

    /** 英镑符号 */
    public static final String SYMBOL_GBP = "£";

    /** Telegram 机器人深链前缀 */
    public static final String TELEGRAM_ME_PREFIX = "https://t.me/";

    /** Telegram HTTP 深链前缀（自动升级至 HTTPS） */
    public static final String TELEGRAM_HTTP_ME_PREFIX = "http://t.me/";

    /** Telegram 裸域名深链前缀 */
    public static final String TELEGRAM_BARE_ME_PREFIX = "t.me/";

    /** HTTPS 协议前缀 */
    public static final String HTTPS_SCHEME_PREFIX = "https://";

    /** Telegram 账号用户名前缀符 */
    public static final String TELEGRAM_HANDLE_PREFIX = "@";

    /** 合法 Telegram 用户名格式正则（不含空格与特殊符号） */
    public static final String TELEGRAM_HANDLE_REGEX = "^@?[A-Za-z0-9_]{3,64}$";

    /** 售后二维码图片响应 Cache-Control 值 */
    public static final String CACHE_CONTROL_QRCODE = "public, max-age=86400";

    /** HTTP Cache-Control 响应头名称 */
    public static final String HEADER_CACHE_CONTROL = "Cache-Control";

    /** 售后客服账号最大允许长度 */
    public static final int SUPPORT_ACCOUNT_MAX_LENGTH = 120;

    /** Web 售后补充说明最大允许长度 */
    public static final int SUPPORT_NOTE_MAX_LENGTH = 500;

    // ==================== 1.586:1 实体金属会员卡视觉预设 ====================

    /** 金属卡面色系 CSS 类名序列（按分类/商品稳定哈希映射） */
    public static final List<String> CARD_FINISH_CLASSES = List.of(
            "gt-finish-ivory",
            "gt-finish-emerald",
            "gt-finish-obsidian",
            "gt-finish-sapphire",
            "gt-finish-bronze",
            "gt-finish-crimson"
    );

    /** 金属卡面右下角工艺铭文序列（与上方色系一一对应） */
    public static final List<String> CARD_FINISH_LABELS = List.of(
            "IVORY GOLD",
            "GREEN GOLD",
            "BLACK GOLD",
            "SAPPHIRE GOLD",
            "AMBER GOLD",
            "CRIMSON GOLD"
    );

    /** 卡面号段掩码前缀 */
    public static final String CARD_SERIAL_MASK_PREFIX = "••••  ••••  ••••  ";

    /** 卡面号段格式化模板（4位补零数字） */
    public static final String CARD_SERIAL_NUMBER_FMT = "%04d";

    /** 卡面默认副标题（自动发货） */
    public static final String CARD_SUBTITLE_AUTO = "INSTANT DELIVERY · READY PASS";

    /** 卡面默认副标题（人工/代发） */
    public static final String CARD_SUBTITLE_MANUAL = "VIP FULFILLMENT · VERIFIED";

    /** 库存状态等级标识：充足 */
    public static final String STOCK_LEVEL_PLENTY = "plenty";

    /** 库存状态等级标识：紧张（低于等于低库存阈值） */
    public static final String STOCK_LEVEL_LOW = "low";

    /** 库存状态等级标识：售罄 */
    public static final String STOCK_LEVEL_OUT = "out";

    /** 库存状态文案：库存充足 */
    public static final String STOCK_LABEL_PLENTY = "库存充足";

    /** 库存状态文案模板：仅剩 N 件 */
    public static final String STOCK_LABEL_LOW_FMT = "仅剩 %d 件";

    /** 库存状态文案：已售罄 */
    public static final String STOCK_LABEL_OUT = "已售罄";

    /** 发货方式徽标文案：自动交付 */
    public static final String BADGE_DELIVERY_AUTO = "⚡ 自动交付";

    /** 发货方式徽标文案：人工交付 */
    public static final String BADGE_DELIVERY_MANUAL = "✎ 人工交付";

    /** 发货方式徽标文案：官方代发 */
    public static final String BADGE_DELIVERY_SUPPLIER = "🚀 官方代发";

    /** 支付选项副标题：USDT 精确金额免手续费 */
    public static final String PAY_SUBTITLE_USDT_FMT = "链上精确金额自动识别 · 预估 %s USDT";

    /** 支付选项副标题：在线支付网关 */
    public static final String PAY_SUBTITLE_GATEWAY = "跳转收银台即时支付 · 自动回调秒发卡";

    /** 支付选项副标题：人工转账审核 */
    public static final String PAY_SUBTITLE_MANUAL = "转账后提交付款单号 · 客服核实后发货";

    /** 支付选项标题：测试模式挡板模拟支付 */
    public static final String PAY_TITLE_TEST_STUB = "🧪 测试支付（挡板模拟，不产生真实资金）";

    /** 支付选项副标题：测试模式挡板模拟支付 */
    public static final String PAY_SUBTITLE_TEST_STUB = "仅测试模式可见 · 下单后可一键模拟到账与发卡";

    /** 支付选项徽标：0 手续费 */
    public static final String PAY_BADGE_ZERO_FEE = "手续费 0.00%";

    /** 支付选项徽标：即时回调 */
    public static final String PAY_BADGE_INSTANT = "即时回调";

    /** 支付选项徽标：人工核验 */
    public static final String PAY_BADGE_MANUAL = "客服核验";

    /** 支付选项徽标：测试挡板 */
    public static final String PAY_BADGE_TEST = "TEST ONLY";

    /** USDT 链上支付选项标题格式化模板 */
    public static final String PAY_TITLE_USDT_NETWORK_FMT = "USDT · %s 链上转账（%s 网络）";

    /** 卡面默认单字母徽章兜底字符 */
    public static final String DEFAULT_CARD_MONOGRAM = "M";

    /** 卡面标题截取最大字符数 */
    public static final int CARD_HEADLINE_MAX_LEN = 18;

    /** 商品亮点副标题截取最大字符数 */
    public static final int HIGHLIGHT_TEXT_MAX_LEN = 38;

    /** 首页最新动态卡片纯文本摘要截取最大字符数 */
    public static final int ANNOUNCEMENT_EXCERPT_MAX_LEN = 160;

    /** 同类推荐商品展示上限 */
    public static final int RELATED_PRODUCT_LIMIT = 3;

    /** 文本截断省略号 */
    public static final String ELLIPSIS = "…";

    /** 属性拼接中点分隔符 */
    public static final String MIDDLE_DOT_SEP = " · ";

    /** 公开订单编号单独传递属性键（未解锁订单详情页仅传递订单号，不传递订单实体） */
    public static final String ATTR_LOCKED_ORDER_NO = "lockedOrderNo";

    /** Hero 扇形展示兜底样卡品牌名列表（当商品库不足 5 件时自动补齐扇面视觉） */
    public static final List<String> HERO_FALLBACK_BRANDS = List.of(
            "CHATGPT", "CLAUDE", "GEMINI", "CURSOR", "MUSE AI"
    );

    /** Hero 扇形展示兜底样卡主标题列表 */
    public static final List<String> HERO_FALLBACK_TITLES = List.of(
            "Pro 500", "Max 20x", "Ultra AI", "Pro 2600", "1B Token"
    );

    /** Hero 扇形展示兜底样卡副标题列表 */
    public static final List<String> HERO_FALLBACK_SUBTITLES = List.of(
            "SELF TOP-UP CARD", "PRIORITY PASS", "OFFICIAL LINK", "DEVELOPER KEY", "INSTANT CDK"
    );
}
