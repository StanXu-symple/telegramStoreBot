package com.tgstore.constant;

/**
 * 面向用户的中文提示文案、异常消息、系统默认备注及 Telegram 交互文案常量类。
 */
public final class MessageConstants {

    private MessageConstants() {
    }

    // ==================== 业务校验与异常文案 ====================

    /** 分类不存在异常前缀 */
    public static final String ERR_CATEGORY_NOT_FOUND = "分类不存在: ";

    /** 分类名称为空异常 */
    public static final String ERR_CATEGORY_NAME_REQUIRED = "分类名称不能为空";

    /** 分类下仍有商品无法删除 */
    public static final String ERR_CATEGORY_HAS_PRODUCTS = "该分类下仍存在商品，请先移除或迁移商品";

    /** 商品不存在异常前缀 */
    public static final String ERR_PRODUCT_NOT_FOUND = "商品不存在: ";

    /** 商品不存在简洁异常 */
    public static final String ERR_PRODUCT_NOT_EXIST = "商品不存在";

    /** 商品名称为空异常 */
    public static final String ERR_PRODUCT_NAME_REQUIRED = "商品名称不能为空";

    /** 商品未选择有效分类异常 */
    public static final String ERR_PRODUCT_CATEGORY_INVALID = "请选择有效分类";

    /** 商品价格无效异常 */
    public static final String ERR_PRODUCT_PRICE_INVALID = "商品价格必须大于 0";

    /** 商品已下架异常 */
    public static final String ERR_PRODUCT_DISABLED = "该商品已下架";

    /** 卡密不存在异常 */
    public static final String ERR_CARD_NOT_FOUND = "卡密不存在";

    /** 已售出或预占卡密禁止删除 */
    public static final String ERR_CARD_CANNOT_DELETE = "仅支持删除未售出/未预占的卡密";

    /** 用户不存在异常前缀 */
    public static final String ERR_USER_NOT_FOUND = "用户不存在: ";

    /** 账号被封禁限制下单 */
    public static final String ERR_USER_BANNED_ORDER = "您的账号已被限制下单，请联系客服";

    /** 账号被封禁限制操作 */
    public static final String ERR_USER_BANNED_OP = "您的账号已被限制操作，请联系客服";

    /** 余额调账金额为 0 异常 */
    public static final String ERR_BALANCE_DELTA_ZERO = "变动金额不能为 0";

    /** 余额不足前缀 */
    public static final String ERR_BALANCE_INSUFFICIENT_PREFIX = "用户余额不足，当前余额：";

    /** 站内余额支付不足提示模板 */
    public static final String ERR_PAY_BALANCE_INSUFFICIENT_FMT = "站内余额不足，当前余额：%s，需要：%s";

    /** 订单不存在异常前缀 */
    public static final String ERR_ORDER_NOT_FOUND = "订单不存在: ";

    /** 支付方式未开启 */
    public static final String ERR_PAYMENT_METHOD_DISABLED = "该支付方式暂未开启";

    /** 充值支付方式未开启 */
    public static final String ERR_RECHARGE_METHOD_DISABLED = "该充值支付方式暂未开启";

    /** 购买数量越界模板 */
    public static final String ERR_QTY_RANGE_FMT = "购买数量需在 %d ~ %d 之间";

    /** 库存不足前缀 */
    public static final String ERR_STOCK_INSUFFICIENT_PREFIX = "商品库存不足，当前可用库存：";

    /** 充值金额越界提示 */
    public static final String ERR_RECHARGE_AMOUNT_RANGE = "充值金额需在 1 ~ 100000 之间";

    /** 无权操作订单 */
    public static final String ERR_ORDER_NO_PERMISSION = "无权操作该订单";

    /** 无权取消订单 */
    public static final String ERR_ORDER_NO_CANCEL_PERMISSION = "无权取消该订单";

    /** 订单当前状态不允许提交凭证 */
    public static final String ERR_ORDER_PROOF_STATUS_PREFIX = "当前订单状态不允许提交凭证：";

    /** 付款凭证为空 */
    public static final String ERR_PAYMENT_PROOF_REQUIRED = "付款凭证不能为空";

    /** 订单状态无法确认收款 */
    public static final String ERR_ORDER_CONFIRM_STATUS_PREFIX = "订单状态无法确认收款：";

    /** 仅待发货订单可人工发货 */
    public static final String ERR_ORDER_DELIVER_STATUS_INVALID = "仅「已支付待发货」订单可执行人工发货";

    /** 发货内容不能为空 */
    public static final String ERR_DELIVERY_CONTENT_REQUIRED = "发货内容不能为空";

    /** 当前状态无法取消订单 */
    public static final String ERR_ORDER_CANCEL_STATUS_PREFIX = "当前状态无法取消订单：";

    /** 充值订单不支持直接退款至余额 */
    public static final String ERR_RECHARGE_REFUND_UNSUPPORTED = "充值订单不支持直接退回余额";

    /** 仅已支付/已完成商品订单可退款 */
    public static final String ERR_ORDER_REFUND_STATUS_INVALID = "仅已支付或已完成商品订单支持退款";

    /** 管理员密码过短 */
    public static final String ERR_ADMIN_PASSWORD_TOO_SHORT = "新密码长度不能少于 6 位";

    /** 管理员账号不存在 */
    public static final String ERR_ADMIN_NOT_FOUND = "管理员账号不存在";

    /** 管理员原密码错误 */
    public static final String ERR_ADMIN_OLD_PASSWORD_WRONG = "当前密码不正确";

    /** Bot Token 未配置提示 */
    public static final String ERR_BOT_TOKEN_NOT_CONFIGURED = "Bot Token 尚未配置";

    /** Telegram API 空响应提示 */
    public static final String ERR_TELEGRAM_EMPTY_RESPONSE = "Telegram API 返回空响应";

    /** 支付回调密钥校验失败提示 */
    public static final String ERR_INVALID_CALLBACK_SECRET = "Invalid callback secret";

    /** USDT 回调缺少订单号提示 */
    public static final String ERR_ORDER_NO_REQUIRED = "order_no is required";

    /** MD5 算法不可用异常 */
    public static final String ERR_MD5_UNAVAILABLE = "MD5 算法不可用";

    /** 数据目录初始化失败异常前缀 */
    public static final String ERR_DATA_DIR_INIT_FAILED = "初始化数据目录失败: ";

    // ==================== 业务默认名称与流水备注 ====================

    /** 余额充值订单默认项目名 */
    public static final String ORDER_NAME_RECHARGE = "账户余额充值";

    /** 购买商品流水备注前缀 */
    public static final String REMARK_BUY_PRODUCT_PREFIX = "购买商品：";

    /** 余额自动支付备注 */
    public static final String REMARK_BALANCE_AUTO_PAY = "余额自动支付";

    /** 订单充值到账备注 */
    public static final String REMARK_RECHARGE_CREDITED = "订单充值到账";

    /** 用户主动取消备注 */
    public static final String REMARK_USER_CANCELLED = "用户主动取消";

    /** 管理员取消订单默认备注 */
    public static final String REMARK_ADMIN_CANCELLED = "管理员取消订单";

    /** 管理员退款默认备注 */
    public static final String REMARK_ADMIN_REFUND = "管理员退款至余额";

    /** 订单退款流水备注前缀 */
    public static final String REMARK_ORDER_REFUND_PREFIX = "订单退款：";

    /** 管理员后台调账默认备注 */
    public static final String REMARK_ADMIN_BALANCE_ADJUST = "管理员后台调账";

    /** USDT 自动监听到账备注 */
    public static final String REMARK_USDT_AUTO_CALLBACK = "USDT 自动监听到账";

    /** 第三方支付网关到账备注 */
    public static final String REMARK_GATEWAY_AUTO_NOTIFY = "第三方支付网关异步通知到账";

    /** 充值到账发货文案前缀 */
    public static final String DELIVERY_RECHARGE_PREFIX = "充值到账 ";

    /** 支付方式展示名：站内余额 */
    public static final String PAY_LABEL_BALANCE = "站内余额";

    /** 支付方式展示名：USDT 前缀 */
    public static final String PAY_LABEL_USDT_PREFIX = "USDT (";

    /** 支付方式展示名：USDT 后缀 */
    public static final String PAY_LABEL_USDT_SUFFIX = ")";

    // ==================== 管理端 Flash 提示文案 ====================

    /** 分类保存成功 */
    public static final String FLASH_CATEGORY_SAVED = "分类保存成功";

    /** 分类删除成功 */
    public static final String FLASH_CATEGORY_DELETED = "分类已删除";

    /** 商品保存成功 */
    public static final String FLASH_PRODUCT_SAVED = "商品保存成功";

    /** 商品上下架切换成功 */
    public static final String FLASH_PRODUCT_TOGGLED = "商品上下架状态已更新";

    /** 卡密导入成功模板 */
    public static final String FLASH_CARDS_IMPORTED_FMT = "成功导入 %d 条卡密";

    /** 卡密删除成功 */
    public static final String FLASH_CARD_DELETED = "卡密已删除";

    /** 确认收款成功 */
    public static final String FLASH_ORDER_CONFIRMED = "已确认收款并触发后续发货/入账流程";

    /** 人工发货成功 */
    public static final String FLASH_ORDER_DELIVERED = "人工发货成功，已通知 Telegram 用户";

    /** 取消订单成功 */
    public static final String FLASH_ORDER_CANCELLED = "订单已取消并释放库存";

    /** 退款成功 */
    public static final String FLASH_ORDER_REFUNDED = "订单已退款至用户站内余额";

    /** 用户余额调整成功 */
    public static final String FLASH_USER_BALANCE_ADJUSTED = "用户余额调整成功";

    /** 用户状态更新成功 */
    public static final String FLASH_USER_STATUS_UPDATED = "用户状态已更新";

    /** Bot 配置保存成功 */
    public static final String FLASH_BOT_SETTINGS_SAVED = "商城与机器人基础配置已保存";

    /** Webhook URL 为空提示 */
    public static final String FLASH_WEBHOOK_URL_REQUIRED = "请先填写并保存公网 HTTPS Webhook 地址";

    /** Webhook 注册成功前缀 */
    public static final String FLASH_WEBHOOK_SYNC_SUCCESS = "Webhook 注册成功：";

    /** Webhook 注册失败前缀 */
    public static final String FLASH_WEBHOOK_SYNC_FAILED = "Webhook 注册失败：";

    /** Webhook 解绑成功 */
    public static final String FLASH_WEBHOOK_DELETE_SUCCESS = "Webhook 已解绑";

    /** Webhook 解绑失败前缀 */
    public static final String FLASH_WEBHOOK_DELETE_FAILED = "解绑失败：";

    /** Webhook 状态查询成功 */
    public static final String FLASH_WEBHOOK_INFO_SUCCESS = "已获取最新 Webhook 状态";

    /** Webhook 状态查询失败前缀 */
    public static final String FLASH_WEBHOOK_INFO_FAILED = "获取 Webhook 状态失败：";

    /** 支付配置保存成功 */
    public static final String FLASH_PAYMENT_SETTINGS_SAVED = "支付渠道配置已保存";

    /** 管理员密码更新成功 */
    public static final String FLASH_PASSWORD_UPDATED = "管理员密码已更新";

    // ==================== Telegram 按钮与交互文案 ====================

    /** 主菜单按钮：浏览商品 */
    public static final String BTN_BROWSE_PRODUCTS = "🛍 浏览商品";

    /** 主菜单按钮：个人中心 */
    public static final String BTN_PROFILE = "👤 个人中心";

    /** 主菜单按钮：我的订单 */
    public static final String BTN_MY_ORDERS = "📦 我的订单";

    /** 主菜单按钮：余额充值 */
    public static final String BTN_RECHARGE = "💰 余额充值";

    /** 主菜单按钮：帮助与客服 */
    public static final String BTN_HELP = "💬 帮助与客服";

    /** 按钮：返回主菜单 */
    public static final String BTN_BACK_HOME = "🏠 返回主菜单";

    /** 按钮：主菜单简称 */
    public static final String BTN_HOME_SHORT = "🏠 主菜单";

    /** 按钮：返回分类 */
    public static final String BTN_BACK_CATEGORIES = "⬅️ 返回分类";

    /** 按钮：返回商品列表 */
    public static final String BTN_BACK_PRODUCTS = "⬅️ 返回商品列表";

    /** 按钮：返回商品详情 */
    public static final String BTN_BACK_PRODUCT = "⬅️ 返回商品";

    /** 按钮：重新选择充值金额 */
    public static final String BTN_BACK_RECHARGE = "⬅️ 重新选择金额";

    /** 按钮：自定义数量 */
    public static final String BTN_CUSTOM_QTY = "✏️ 自定义数量";

    /** 按钮：自定义金额 */
    public static final String BTN_CUSTOM_AMOUNT = "✏️ 自定义";

    /** 按钮：前往在线支付 */
    public static final String BTN_GO_ONLINE_PAY = "🌐 前往在线支付";

    /** 按钮：提交付款凭证 */
    public static final String BTN_SUBMIT_PROOF = "📤 提交付款凭证";

    /** 按钮：刷新状态 */
    public static final String BTN_REFRESH_STATUS = "🔄 刷新状态";

    /** 按钮：刷新订单状态 */
    public static final String BTN_REFRESH_ORDER = "🔄 刷新订单状态";

    /** 按钮：取消订单 */
    public static final String BTN_CANCEL_ORDER = "❌ 取消订单";

    /** 提示：账号已被封禁 */
    public static final String TG_USER_BANNED_MSG = "⛔ 您的账号已被管理员封禁，如有疑问请联系客服。";

    /** 弹窗提示：账号受限 */
    public static final String TG_USER_BANNED_ALERT = "您的账号已被限制使用";

    /** 提示：已取消当前输入 */
    public static final String TG_CANCELLED_INPUT = "已取消当前输入操作。";

    /** 提示：请发送付款凭证 */
    public static final String TG_ASK_PROOF_RETRY = "请发送付款单号、交易哈希(TxHash)或带说明的付款截图（发送 /cancel 取消）。";

    /** 提示：请输入正整数数量 */
    public static final String TG_ASK_CUSTOM_QTY = "请输入要购买的数量（正整数），发送 /cancel 可取消。";

    /** 提示：无效数量重输 */
    public static final String TG_INVALID_QTY_RETRY = "请输入有效的正整数数量，或发送 /cancel 取消。";

    /** 提示：请输入充值金额 */
    public static final String TG_ASK_CUSTOM_RECHARGE = "请输入要充值的金额（数字，例如 50），发送 /cancel 可取消。";

    /** 提示：无效金额重输 */
    public static final String TG_INVALID_RECHARGE_RETRY = "请输入有效的数字金额（例如 50 或 99.5），或发送 /cancel 取消。";

    /** 提示：充值金额越界重输 */
    public static final String TG_RECHARGE_RANGE_RETRY = "充值金额需在 1 ~ 100000 之间，请重新输入或发送 /cancel 取消。";

    /** 弹窗：请回复购买数量 */
    public static final String TG_TOAST_INPUT_QTY = "请直接回复购买数量";

    /** 弹窗：请回复充值金额 */
    public static final String TG_TOAST_INPUT_RECHARGE = "请回复充值金额";

    /** 弹窗：正在创建订单 */
    public static final String TG_TOAST_CREATING_ORDER = "正在创建订单...";

    /** 弹窗：正在创建充值订单 */
    public static final String TG_TOAST_CREATING_RECHARGE = "正在创建充值订单...";

    /** 弹窗：无权查看订单 */
    public static final String TG_TOAST_NO_VIEW_ORDER = "无权查看此订单";

    /** 弹窗：无权操作订单 */
    public static final String TG_TOAST_NO_OP_ORDER = "无权操作此订单";

    /** 弹窗：已刷新 */
    public static final String TG_TOAST_REFRESHED = "已刷新";

    /** 弹窗：请发送付款凭证 */
    public static final String TG_TOAST_SEND_PROOF = "请发送付款凭证";

    /** 弹窗：订单已取消 */
    public static final String TG_TOAST_ORDER_CANCELLED = "订单已取消";

    /** 弹窗：未知操作 */
    public static final String TG_TOAST_UNKNOWN_ACTION = "未知操作";

    /** 图片凭证前缀 */
    public static final String PROOF_IMAGE_CAPTION_PREFIX = "[图片凭证] ";

    /** 纯图片凭证前缀 */
    public static final String PROOF_IMAGE_FILE_PREFIX = "[图片凭证 file_id=";

    /** 纯图片凭证后缀 */
    public static final String PROOF_IMAGE_FILE_SUFFIX = "]";

    /** USDT 地址未配置占位提示 */
    public static final String TG_USDT_ADDRESS_UNSET = "管理员未配置地址，请联系客服";
}
