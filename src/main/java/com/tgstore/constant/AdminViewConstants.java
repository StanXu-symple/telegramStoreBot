package com.tgstore.constant;

/**
 * Thymeleaf 管理端视图模板名与 Model / Flash 属性键常量类。
 */
public final class AdminViewConstants {

    private AdminViewConstants() {
    }

    // ==================== Thymeleaf 逻辑视图名 ====================

    /** 管理员登录页 */
    public static final String VIEW_LOGIN = "login";

    /** 仪表盘页 */
    public static final String VIEW_DASHBOARD = "admin/dashboard";

    /** 分类管理页 */
    public static final String VIEW_CATEGORIES = "admin/categories";

    /** 商品管理页 */
    public static final String VIEW_PRODUCTS = "admin/products";

    /** 卡密池管理页 */
    public static final String VIEW_CARDS = "admin/cards";

    /** 订单列表页 */
    public static final String VIEW_ORDERS = "admin/orders";

    /** 订单详情页 */
    public static final String VIEW_ORDER_DETAIL = "admin/order-detail";

    /** 用户与余额管理页 */
    public static final String VIEW_USERS = "admin/users";

    /** Bot 与支付配置页 */
    public static final String VIEW_SETTINGS = "admin/settings";

    /** 工单管理页 */
    public static final String VIEW_TICKETS = "admin/tickets";

    /** 工单详情页 */
    public static final String VIEW_TICKET_DETAIL = "admin/ticket-detail";

    /** 公告管理页 */
    public static final String VIEW_ANNOUNCEMENTS = "admin/announcements";

    /** 挡板配置 / 测试支付页 */
    public static final String VIEW_TEST_PAYMENTS = "admin/test-payments";

    /** 礼品卡管理页 */
    public static final String VIEW_GIFT_CARDS = "admin/gift-cards";

    // ==================== Model / Flash 属性键 ====================

    /** 商城名称（全局导航展示） */
    public static final String ATTR_STORE_NAME = "storeName";

    /** 基础计价货币（全局展示） */
    public static final String ATTR_STORE_CURRENCY = "storeCurrency";

    /** 当前请求 URI（侧边栏高亮判断） */
    public static final String ATTR_CURRENT_URI = "currentUri";

    /** 操作成功提示 Flash 键 */
    public static final String ATTR_SUCCESS_MESSAGE = "successMessage";

    /** 操作失败提示 Flash 键 */
    public static final String ATTR_ERROR_MESSAGE = "errorMessage";

    /** 仪表盘统计指标对象 */
    public static final String ATTR_STATS = "stats";

    /** 最近订单列表 */
    public static final String ATTR_RECENT_ORDERS = "recentOrders";

    /** 低库存商品库存映射 */
    public static final String ATTR_LOW_STOCK_MAP = "lowStockMap";

    /** 分类列表 */
    public static final String ATTR_CATEGORIES = "categories";

    /** 分类 ID 到名称映射 */
    public static final String ATTR_CATEGORY_NAME_MAP = "categoryNameMap";

    /** 当前编辑对象 */
    public static final String ATTR_EDITING = "editing";

    /** 商品列表 */
    public static final String ATTR_PRODUCTS = "products";

    /** 商品可用库存映射 */
    public static final String ATTR_STOCK_MAP = "stockMap";

    /** 单个商品对象 */
    public static final String ATTR_PRODUCT = "product";

    /** 卡密列表 */
    public static final String ATTR_CARDS = "cards";

    /** 商品可用卡密数量 */
    public static final String ATTR_AVAILABLE_STOCK = "availableStock";

    /** 订单列表 */
    public static final String ATTR_ORDERS = "orders";

    /** 单个订单对象 */
    public static final String ATTR_ORDER = "order";

    /** 买家用户对象 */
    public static final String ATTR_BUYER = "buyer";

    /** Web 订单关联的扩展凭证元数据对象（非 Web 订单时为空） */
    public static final String ATTR_WEB_ORDER_META = "webOrderMeta";

    /** 订单 ID 到 Web 订单扩展元数据映射 */
    public static final String ATTR_WEB_META_MAP = "webMetaMap";

    /** 用户 ID 到用户对象映射 */
    public static final String ATTR_USER_MAP = "userMap";

    /** 当前筛选订单状态 */
    public static final String ATTR_SELECTED_STATUS = "selectedStatus";

    /** 全部订单状态枚举 */
    public static final String ATTR_STATUSES = "statuses";

    /** Telegram 用户列表 */
    public static final String ATTR_USERS = "users";

    /** 余额流水列表 */
    public static final String ATTR_BALANCE_LOGS = "balanceLogs";

    /** 系统配置键值映射 */
    public static final String ATTR_SETTINGS = "settings";

    /** 当前登录管理员是否必须先修改密码 */
    public static final String ATTR_MUST_CHANGE_PASSWORD = "mustChangePassword";

    /** 工单列表 */
    public static final String ATTR_TICKETS = "tickets";

    /** 单个工单对象 */
    public static final String ATTR_TICKET = "ticket";

    /** 工单往来记录列表 */
    public static final String ATTR_TICKET_REPLIES = "ticketReplies";

    /** 当前筛选工单状态 */
    public static final String ATTR_SELECTED_TICKET_STATUS = "selectedTicketStatus";

    /** 公告列表 */
    public static final String ATTR_ANNOUNCEMENTS = "announcements";

    /** 全部公告类型枚举 */
    public static final String ATTR_ANNOUNCEMENT_TYPES = "announcementTypes";

    /** 全部会员等级枚举 */
    public static final String ATTR_MEMBERSHIP_LEVELS = "membershipLevels";

    /** 全部商品发货形态枚举 */
    public static final String ATTR_PRODUCT_FORMS = "productForms";

    /** 商品扩展信息对象 */
    public static final String ATTR_PRODUCT_DETAIL = "productDetail";

    /** Webhook 实时查询信息 */
    public static final String ATTR_WEBHOOK_INFO = "webhookInfo";

    /** 测试模式是否开启（挡板页展示） */
    public static final String ATTR_TEST_MODE_ENABLED = "testModeEnabled";

    /** 测试模式环境变量覆盖值（挡板页展示，未设置时为空串） */
    public static final String ATTR_TEST_MODE_ENV = "testModeEnv";

    /** 待模拟的测试订单列表 */
    public static final String ATTR_TEST_ORDERS = "testOrders";

    /** 全部模拟场景枚举 */
    public static final String ATTR_STUB_SCENARIOS = "stubScenarios";

    /** 后台调账参考单号标识 */
    public static final String ADMIN_ADJUST_REF = "ADMIN";

    /** 表单布尔参数默认值 */
    public static final String DEFAULT_FALSE = "false";

    /** 表单数值默认值 0 */
    public static final String DEFAULT_ZERO = "0";

    /** 表单最小限购默认值 1 */
    public static final String DEFAULT_MIN_QTY = "1";

    /** 表单最大限购默认值 20 */
    public static final String DEFAULT_MAX_QTY = "20";

    /** 新建公告默认类型参数值 */
    public static final String DEFAULT_ANNOUNCEMENT_TYPE = "GENERAL";

    // ==================== 列表查询条件与弹框回显属性键 ====================

    /** 通用关键词查询条件属性键 */
    public static final String ATTR_KEYWORD = "keyword";

    /** 启用/上架布尔状态查询条件属性键 */
    public static final String ATTR_SELECTED_ENABLED = "selectedEnabled";

    /** 所属分类 ID 查询条件属性键 */
    public static final String ATTR_SELECTED_CATEGORY_ID = "selectedCategoryId";

    /** 商品发货方式查询条件属性键 */
    public static final String ATTR_SELECTED_DELIVERY_TYPE = "selectedDeliveryType";

    /** 商品可选发货方式列表属性键（排除余额充值专用枚举） */
    public static final String ATTR_DELIVERY_TYPES = "deliveryTypes";

    /** 公告类型查询条件属性键 */
    public static final String ATTR_SELECTED_TYPE = "selectedType";

    /** 公告推送状态查询条件属性键 */
    public static final String ATTR_SELECTED_PUBLISH_STATUS = "selectedPublishStatus";

    /** 未筛选前的全量记录总数属性键 */
    public static final String ATTR_TOTAL_COUNT = "totalCount";

    /** 分类 ID 到关联商品数量映射属性键 */
    public static final String ATTR_CATEGORY_PRODUCT_COUNT_MAP = "categoryProductCountMap";

    /** 商品 ID 到扩展信息对象映射属性键 */
    public static final String ATTR_PRODUCT_DETAIL_MAP = "productDetailMap";

    /** 商品 ID 到纯文本摘要映射属性键（过滤 Typora/Markdown 语法符号后供列表展示） */
    public static final String ATTR_PRODUCT_SUMMARY_MAP = "productSummaryMap";

    /** 商品新增/编辑弹框当前激活 Tab 属性键 */
    public static final String ATTR_ACTIVE_PRODUCT_TAB = "activeProductTab";

    /** 商品弹框 Tab：基本信息 */
    public static final String PRODUCT_TAB_BASIC = "basic";

    /** 商品弹框 Tab：发货设置（参考 acg-faka 商品发货设置） */
    public static final String PRODUCT_TAB_DELIVERY = "delivery";

    /** 商品弹框 Tab：商品详情（Typora 格式） */
    public static final String PRODUCT_TAB_DETAIL = "detail";

    /** 全部自动出卡顺序枚举列表属性键 */
    public static final String ATTR_CARD_DISPATCH_MODES = "cardDispatchModes";

    /** 当前筛选的自动出卡顺序属性键 */
    public static final String ATTR_SELECTED_DISPATCH_MODE = "selectedDispatchMode";

    /** 商品发货留言允许存储的最大字符数 */
    public static final int PRODUCT_DELIVERY_MESSAGE_MAX_LENGTH = 5_000;

    /** 卡密单条内容允许存储的最大字符数 */
    public static final int CARD_CONTENT_MAX_LENGTH = 4_000;

    /** 卡密备注信息允许存储的最大字符数 */
    public static final int CARD_NOTE_MAX_LENGTH = 300;

    /** 后台商品列表摘要展示最大字符长度 */
    public static final int PRODUCT_SUMMARY_MAX_LENGTH = 120;

    /** 商品详情 Typora 文本允许存储的最大字符数 */
    public static final int PRODUCT_DESCRIPTION_MAX_LENGTH = 50_000;

    /** 公告 ID 到纯文本摘要映射属性键（过滤 Markdown 语法后供后台表格预览） */
    public static final String ATTR_ANNOUNCEMENT_SUMMARY_MAP = "announcementSummaryMap";

    /** 公告新建/编辑弹框当前激活 Tab 属性键 */
    public static final String ATTR_ACTIVE_ANNOUNCEMENT_TAB = "activeAnnouncementTab";

    /** 后台公告列表摘要展示最大字符长度 */
    public static final int ANNOUNCEMENT_SUMMARY_MAX_LENGTH = 140;

    /** 公告正文 Markdown 文本允许存储的最大字符数 */
    public static final int ANNOUNCEMENT_CONTENT_MAX_LENGTH = 50_000;

    // ==================== 管理端数据导入导出备份常量 ====================

    /** 备份 JSON 协议版本号 */
    public static final int BACKUP_SCHEMA_VERSION = 1;

    /** 备份模块标识：商品分类 */
    public static final String BACKUP_MODULE_CATEGORIES = "categories";

    /** 备份模块标识：商品与卡密 */
    public static final String BACKUP_MODULE_PRODUCTS = "products";

    /** 备份模块标识：商城公告 */
    public static final String BACKUP_MODULE_ANNOUNCEMENTS = "announcements";

    /** 导出备份文件名时间戳格式 */
    public static final String BACKUP_FILENAME_TIME_PATTERN = "yyyyMMdd-HHmmss";

    /** 分类导出文件名前缀 */
    public static final String BACKUP_FILE_CATEGORIES_PREFIX = "categories-backup-";

    /** 商品导出文件名前缀 */
    public static final String BACKUP_FILE_PRODUCTS_PREFIX = "products-backup-";

    /** 公告导出文件名前缀 */
    public static final String BACKUP_FILE_ANNOUNCEMENTS_PREFIX = "announcements-backup-";

    /** 备份文件 JSON 扩展名 */
    public static final String BACKUP_FILE_JSON_EXT = ".json";

    /** 下载附件响应头名称 */
    public static final String HEADER_CONTENT_DISPOSITION = "Content-Disposition";

    /** Content-Disposition 附件文件名前缀 */
    public static final String ATTACHMENT_FILENAME_PREFIX = "attachment; filename=\"";

    /** Content-Disposition 附件文件名后缀 */
    public static final String ATTACHMENT_FILENAME_SUFFIX = "\"";

    /** 管理端导入 JSON 备份文件允许的最大字节数（5MB） */
    public static final long MAX_IMPORT_FILE_BYTES = 5L * 1024 * 1024;

    /** 是否通过直链 editId 参数自动弹出编辑弹框标记属性键 */
    public static final String ATTR_OPEN_EDIT_MODAL = "openEditModal";

    /** 公告推送状态筛选值：已推送 */
    public static final String PUBLISH_STATUS_PUBLISHED = "PUBLISHED";

    /** 公告推送状态筛选值：未推送 */
    public static final String PUBLISH_STATUS_UNPUBLISHED = "UNPUBLISHED";

    /** 商品可选预设图标列表属性键 */
    public static final String ATTR_PRODUCT_ICON_PRESETS = "productIconPresets";

    /** 商品图标分组名列表属性键 */
    public static final String ATTR_PRODUCT_ICON_GROUPS = "productIconGroups";

    /** 商品图标允许存储的最大字符长度（兼容复合 Emoji / ZWJ 序列并防止误粘贴长文本） */
    public static final int MAX_PRODUCT_ICON_LENGTH = 16;

    /** 商品简称允许存储的最大字符长度 */
    public static final int MAX_PRODUCT_SHORT_NAME_LENGTH = 60;

    // ==================== 系统设置页 Tab 标识与属性键 ====================

    /** 设置页当前激活的主 Tab 属性键 */
    public static final String ATTR_ACTIVE_TAB = "activeTab";

    /** 支付渠道配置当前激活的子 Tab 属性键 */
    public static final String ATTR_ACTIVE_PAY_TAB = "activePayTab";

    /** 设置页主 Tab：商城与展示 */
    public static final String SETTINGS_TAB_STORE = "store";

    /** 设置页主 Tab：Bot 与 Webhook */
    public static final String SETTINGS_TAB_BOT = "bot";

    /** 设置页主 Tab：支付渠道 */
    public static final String SETTINGS_TAB_PAYMENTS = "payments";

    /** 设置页主 Tab：会员与分销 */
    public static final String SETTINGS_TAB_MEMBERSHIP = "membership";

    /** 设置页主 Tab：账号安全 */
    public static final String SETTINGS_TAB_SECURITY = "security";

    /** 设置页主 Tab：邮件发信（SMTP） */
    public static final String SETTINGS_TAB_SMTP = "smtp";

    /** 设置页主 Tab：人机验证防刷（Turnstile / PoW） */
    public static final String SETTINGS_TAB_CAPTCHA = "captcha";

    /** 设置页主 Tab：售后与客服（QQ / 微信 / Telegram） */
    public static final String SETTINGS_TAB_SUPPORT = "support";

    /** SMTP 授权码掩码展示属性键 */
    public static final String ATTR_SMTP_PASSWORD_MASKED = "smtpPasswordMasked";

    /** SMTP 授权码是否已配置属性键 */
    public static final String ATTR_SMTP_PASSWORD_CONFIGURED = "smtpPasswordConfigured";

    /** 礼品卡列表属性键 */
    public static final String ATTR_GIFT_CARDS = "giftCards";

    /** 礼品卡状态枚举列表属性键 */
    public static final String ATTR_GIFT_CARD_STATUSES = "giftCardStatuses";

    /** 本次新生成的礼品卡卡密原文列表 Flash 属性键 */
    public static final String ATTR_GENERATED_CODES = "generatedCodes";

    /** 支付渠道子 Tab：余额与测试模式 */
    public static final String PAY_SUBTAB_GENERAL = "general";

    /** 支付渠道子 Tab：USDT 多链收款 */
    public static final String PAY_SUBTAB_USDT = "usdt";

    /** 支付渠道子 Tab：第三方支付网关 */
    public static final String PAY_SUBTAB_GATEWAY = "gateway";

    /** 支付渠道子 Tab：人工转账确认 */
    public static final String PAY_SUBTAB_MANUAL = "manual";

    // ==================== 卡密管理页面（/admin/cards）属性与分页常量 ====================

    /** 商品 ID 到商品对象映射属性键 */
    public static final String ATTR_PRODUCT_MAP = "productMap";

    /** 订单 ID 到订单对象映射属性键 */
    public static final String ATTR_ORDER_MAP = "orderMap";

    /** 当前筛选所属商品 ID 属性键 */
    public static final String ATTR_SELECTED_PRODUCT_ID = "selectedProductId";

    /** 当前筛选卡密状态属性键 */
    public static final String ATTR_SELECTED_CARD_STATUS = "selectedCardStatus";

    /** 全部卡密状态枚举列表属性键 */
    public static final String ATTR_CARD_STATUSES = "cardStatuses";

    /** 当前筛选卡密备注关键词属性键 */
    public static final String ATTR_CARD_NOTE = "note";

    /** 当前筛选关联订单号属性键 */
    public static final String ATTR_CARD_ORDER_NO = "orderNo";

    /** 卡密库存多维统计摘要对象属性键 */
    public static final String ATTR_CARD_STATS = "cardStats";

    /** 卡密分页当前页码（从 1 开始）属性键 */
    public static final String ATTR_CARD_PAGE = "currentPage";

    /** 卡密分页每页条数属性键 */
    public static final String ATTR_CARD_PAGE_SIZE = "pageSize";

    /** 卡密分页总页数属性键 */
    public static final String ATTR_CARD_TOTAL_PAGES = "totalPages";

    /** 当前筛选条件命中的卡密总条数属性键 */
    public static final String ATTR_CARD_MATCHED_COUNT = "matchedCount";

    /** 卡密导出后置处理策略枚举列表属性键 */
    public static final String ATTR_CARD_EXPORT_POST_ACTIONS = "exportPostActions";

    /** 表单布尔参数默认值 true */
    public static final String DEFAULT_TRUE = "true";

    /** 卡密管理默认页码字符串 */
    public static final String DEFAULT_CARD_PAGE_STR = "1";

    /** 卡密管理默认每页条数字符串 */
    public static final String DEFAULT_CARD_PAGE_SIZE_STR = "50";

    /** 卡密管理默认每页条数 */
    public static final int DEFAULT_CARD_PAGE_SIZE = 50;

    /** 卡密管理允许的最大每页条数 */
    public static final int MAX_CARD_PAGE_SIZE = 200;

    /** 卡密文本导出文件名前缀 */
    public static final String CARD_EXPORT_FILE_PREFIX = "cards-export-";

    /** 卡密文本导出文件扩展名 */
    public static final String CARD_EXPORT_FILE_TXT_EXT = ".txt";

    /** 纯文本 UTF-8 响应类型 */
    public static final String MEDIA_TYPE_TEXT_UTF8 = "text/plain;charset=UTF-8";
}
