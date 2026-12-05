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

    /** 分类图标过长异常 */
    public static final String ERR_CATEGORY_ICON_TOO_LONG = "分类图标长度不能超过 16 个字符，请选择或输入单个 Emoji 图标";

    /** 商品不存在异常前缀 */
    public static final String ERR_PRODUCT_NOT_FOUND = "商品不存在: ";

    /** 商品不存在简洁异常 */
    public static final String ERR_PRODUCT_NOT_EXIST = "商品不存在";

    /** 商品名称为空异常 */
    public static final String ERR_PRODUCT_NAME_REQUIRED = "商品名称不能为空";

    /** 商品简称过长异常 */
    public static final String ERR_PRODUCT_SHORT_NAME_TOO_LONG = "商品简称长度不能超过 60 个字符";

    /** 商品未选择有效分类异常 */
    public static final String ERR_PRODUCT_CATEGORY_INVALID = "请选择有效分类";

    /** 商品价格无效异常 */
    public static final String ERR_PRODUCT_PRICE_INVALID = "商品价格必须大于 0";

    /** 商品图标过长异常 */
    public static final String ERR_PRODUCT_ICON_TOO_LONG = "商品图标长度不能超过 16 个字符，请选择或输入单个 Emoji 图标";

    /** 商品详情 Typora 文本过长异常 */
    public static final String ERR_PRODUCT_DESCRIPTION_TOO_LONG = "商品详情内容过长，请控制在 50000 字符以内";

    /** 商品发货留言过长异常 */
    public static final String ERR_PRODUCT_DELIVERY_MESSAGE_TOO_LONG = "发货留言内容过长，请控制在 5000 字符以内";

    /** 商品导入自动出卡顺序枚举非法提示前缀 */
    public static final String ERR_IMPORT_DISPATCH_MODE_INVALID_PREFIX = "备份文件中包含不支持的自动出卡顺序：";

    /** 公告正文 Markdown 文本过长异常 */
    public static final String ERR_ANNOUNCEMENT_CONTENT_TOO_LONG = "公告正文内容过长，请控制在 50000 字符以内";

    // ==================== 管理端数据备份导入导出提示文案 ====================

    /** 导入模块中文名：商品分类 */
    public static final String MODULE_LABEL_CATEGORIES = "商品分类（categories）";

    /** 导入模块中文名：商品与卡密 */
    public static final String MODULE_LABEL_PRODUCTS = "商品与卡密（products）";

    /** 导入模块中文名：商城公告 */
    public static final String MODULE_LABEL_ANNOUNCEMENTS = "商城公告（announcements）";

    /** 导入文件为空提示 */
    public static final String ERR_IMPORT_FILE_EMPTY = "请选择要导入的 JSON 备份文件";

    /** 导入文件超限提示 */
    public static final String ERR_IMPORT_FILE_TOO_LARGE = "导入文件过大，请控制在 5MB 以内";

    /** 导入 JSON 解析失败提示 */
    public static final String ERR_IMPORT_JSON_INVALID = "备份文件解析失败，请上传由本系统导出的有效 UTF-8 JSON 文件";

    /** 导入模块类型不匹配模板 */
    public static final String ERR_IMPORT_MODULE_MISMATCH_FMT =
            "导入文件类型不匹配：当前页面需要「%s」备份文件，实际上传的模块为「%s」";

    /** 备份记录主键无效提示 */
    public static final String ERR_IMPORT_ID_INVALID = "备份记录缺少有效的正整数主键 ID";

    /** 备份文件内主键重复提示前缀 */
    public static final String ERR_IMPORT_DUPLICATE_ID_PREFIX = "备份文件中存在重复的主键 ID：";

    /** 商品导入缺少前置分类异常模板 */
    public static final String ERR_IMPORT_MISSING_CATEGORIES_FMT =
            "导入中断：商品关联的所属分类 ID %s 在当前库中不存在，请先前往「商品分类」页面导入分类备份文件后再导入商品";

    /** 商品导入发货方式枚举非法提示前缀 */
    public static final String ERR_IMPORT_DELIVERY_TYPE_INVALID_PREFIX = "备份文件中包含不支持的发货方式：";

    /** 商品导入发货形态枚举非法提示前缀 */
    public static final String ERR_IMPORT_PRODUCT_FORM_INVALID_PREFIX = "备份文件中包含不支持的发货形态：";

    /** 公告导入类型枚举非法提示前缀 */
    public static final String ERR_IMPORT_ANNOUNCEMENT_TYPE_INVALID_PREFIX = "备份文件中包含不支持的公告类型：";

    /** 分类导入成功提示模板 */
    public static final String FLASH_CATEGORIES_IMPORTED_FMT =
            "分类数据导入完成：共处理 %d 条（新增 %d 条，沿用原主键更新 %d 条）";

    /** 商品导入成功提示模板 */
    public static final String FLASH_PRODUCTS_IMPORTED_FMT =
            "商品数据导入完成：共处理 %d 个商品（新增 %d 个，沿用原主键更新 %d 个），同步恢复未售可用卡密 %d 条";

    /** 公告导入成功提示模板 */
    public static final String FLASH_ANNOUNCEMENTS_IMPORTED_FMT =
            "公告数据导入完成：共处理 %d 条（新增 %d 条，沿用原主键更新 %d 条）";

    /** Telegram 公告广播消息标题前缀 */
    public static final String TG_ANNOUNCEMENT_BROADCAST_PREFIX = "📰 ";

    /** Telegram Markdown 提示框标签：说明 */
    public static final String TG_MD_CALLOUT_NOTE = "ℹ️ 说明";

    /** Telegram Markdown 提示框标签：提示 */
    public static final String TG_MD_CALLOUT_TIP = "💡 提示";

    /** Telegram Markdown 提示框标签：重要 */
    public static final String TG_MD_CALLOUT_IMPORTANT = "📌 重要";

    /** Telegram Markdown 提示框标签：注意 */
    public static final String TG_MD_CALLOUT_WARNING = "⚠️ 注意";

    /** Telegram Markdown 提示框标签：必读 */
    public static final String TG_MD_CALLOUT_CAUTION = "🚨 必读";

    /** 商品已下架异常 */
    public static final String ERR_PRODUCT_DISABLED = "该商品已下架";

    /** 卡密不存在异常 */
    public static final String ERR_CARD_NOT_FOUND = "卡密不存在";

    /** 已售出或预占卡密禁止删除 */
    public static final String ERR_CARD_CANNOT_DELETE = "仅支持删除可用或已锁定的未售卡密，预占中或已售出卡密不可删除";

    /** 卡密内容为空异常 */
    public static final String ERR_CARD_CONTENT_REQUIRED = "请输入有效的卡密内容";

    /** 卡密单条内容过长异常 */
    public static final String ERR_CARD_CONTENT_TOO_LONG = "单条卡密内容长度不能超过 4000 个字符";

    /** 卡密备注过长异常 */
    public static final String ERR_CARD_NOTE_TOO_LONG = "卡密备注长度不能超过 300 个字符";

    /** 已售出或预占卡密禁止编辑 */
    public static final String ERR_CARD_CANNOT_EDIT = "仅支持修改可用或已锁定的未售卡密";

    /** 仅可用状态卡密支持锁定 */
    public static final String ERR_CARD_CANNOT_LOCK = "仅「可用」状态的卡密可执行锁定冻结";

    /** 仅已锁定状态卡密支持解锁 */
    public static final String ERR_CARD_CANNOT_UNLOCK = "仅「已锁定」状态的卡密可执行解锁恢复";

    /** 批量操作未勾选卡密提示 */
    public static final String ERR_CARD_BATCH_EMPTY = "请至少勾选一条要操作的卡密记录";

    /** 批量操作类型为空提示 */
    public static final String ERR_CARD_BATCH_ACTION_REQUIRED = "请选择有效的批量操作类型";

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

    /** 仅待支付订单可执行过期关闭前缀 */
    public static final String ERR_ORDER_EXPIRE_STATUS_PREFIX = "仅待支付订单可执行过期关闭，当前状态：";

    /** 充值订单不支持直接退款至余额 */
    public static final String ERR_RECHARGE_REFUND_UNSUPPORTED = "充值订单不支持直接退回余额";

    /** 仅已支付/已完成商品订单可退款 */
    public static final String ERR_ORDER_REFUND_STATUS_INVALID = "仅已支付或已完成商品订单支持退款";

    /** 管理员密码过短 */
    public static final String ERR_ADMIN_PASSWORD_TOO_SHORT = "新密码长度不能少于 12 位";

    /** 管理员账号不存在（登录失败时不透露尝试的用户名，见 SecurityConfig） */
    public static final String ERR_ADMIN_NOT_FOUND = "管理员账号不存在";

    /** 管理员原密码错误 */
    public static final String ERR_ADMIN_OLD_PASSWORD_WRONG = "当前密码不正确";

    /** 初始管理员用户名未设置 */
    public static final String ERR_ADMIN_INITIAL_USERNAME_REQUIRED = "管理员初始用户名未设置，请通过 ADMIN_USERNAME 环境变量设置";

    /** 初始管理员密码未设置 */
    public static final String ERR_ADMIN_INITIAL_PASSWORD_REQUIRED = "管理员初始密码未设置，请通过 ADMIN_PASSWORD 环境变量设置不少于 12 位的强密码";

    /** 初始管理员密码为公开默认口令 */
    public static final String ERR_ADMIN_INITIAL_PASSWORD_DEFAULT = "管理员初始密码为公开默认口令，请通过 ADMIN_PASSWORD 环境变量设置新的强密码";

    /** 初始管理员密码过短 */
    public static final String ERR_ADMIN_INITIAL_PASSWORD_TOO_SHORT = "管理员初始密码长度不能少于 12 位，请通过 ADMIN_PASSWORD 环境变量设置更强的密码";

    /** Bot Token 未配置提示 */
    public static final String ERR_BOT_TOKEN_NOT_CONFIGURED = "Bot Token 尚未配置";

    /** Telegram API 空响应提示 */
    public static final String ERR_TELEGRAM_EMPTY_RESPONSE = "Telegram API 返回空响应";

    /** Telegram API 请求失败通用提示（不向管理后台暴露内部异常文本，见 H4/L1） */
    public static final String ERR_TELEGRAM_REQUEST_FAILED = "Telegram API 请求失败，请稍后重试";

    /** 支付回调密钥校验失败提示 */
    public static final String ERR_INVALID_CALLBACK_SECRET = "Invalid callback secret";

    /** USDT 回调缺少订单号提示 */
    public static final String ERR_ORDER_NO_REQUIRED = "order_no is required";

    /** USDT 回调缺少 TxHash 提示（TxHash 必填，用于去重，见 H3） */
    public static final String ERR_TX_HASH_REQUIRED = "tx_hash is required";

    /** USDT 回调 TxHash 已被其他订单使用提示 */
    public static final String ERR_TX_HASH_REUSED = "tx_hash already used by another order";

    /** MD5 算法不可用异常 */
    public static final String ERR_MD5_UNAVAILABLE = "MD5 算法不可用";

    /** 挡板支付：测试模式未开启 */
    public static final String ERR_TEST_MODE_DISABLED = "测试模式未开启，挡板支付不可用";

    /** 挡板支付：仅测试订单可用 */
    public static final String ERR_NOT_TEST_ORDER = "仅测试订单可使用挡板支付模拟";

    /** 挡板支付：订单当前状态不可模拟到账前缀 */
    public static final String ERR_STUB_ORDER_NOT_PENDING_PREFIX = "仅待支付订单可模拟到账，当前状态：";

    /** 挡板支付：渠道不支持该模拟场景 */
    public static final String ERR_STUB_SCENARIO_UNSUPPORTED = "该支付渠道不支持此模拟场景";

    /** 挡板支付：重复 TxHash 场景暂无可用 TxHash */
    public static final String ERR_STUB_NO_USED_TX_HASH = "暂无已被使用的 TxHash，请先完成一笔模拟支付再试重复场景";

    /** 挡板支付：网关签名密钥未配置 */
    public static final String ERR_STUB_GATEWAY_SECRET_UNSET = "第三方网关签名密钥未配置，无法模拟网关通知";

    /** 挡板支付：未知模拟场景前缀 */
    public static final String ERR_STUB_SCENARIO_UNKNOWN_PREFIX = "未知的模拟场景：";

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

    /** USDT 精确金额自动匹配到账备注 */
    public static final String REMARK_USDT_EXACT_MATCH = "USDT 精确金额自动匹配到账";

    /** 第三方支付网关到账备注 */
    public static final String REMARK_GATEWAY_AUTO_NOTIFY = "第三方支付网关异步通知到账";

    /** 挡板模拟：人工转账凭证内容（测试桩数据，无真实资金） */
    public static final String REMARK_TEST_MANUAL_PROOF = "TEST-STUB 人工转账凭证（挡板模拟）";

    /** 挡板模拟：人工审核通过备注 */
    public static final String REMARK_TEST_MANUAL_APPROVED = "挡板模拟：人工审核通过（测试）";

    /** 挡板模拟：测试充值发货文案（明确未实际入账，避免假钱混入真实余额） */
    public static final String DELIVERY_TEST_RECHARGE_NOTE = "🧪 测试充值（挡板模拟）：未实际入账，仅用于验证流程";

    /** 充值到账发货文案前缀 */
    public static final String DELIVERY_RECHARGE_PREFIX = "充值到账 ";

    /** 支付方式展示名：站内余额 */
    public static final String PAY_LABEL_BALANCE = "站内余额";

    /** 支付方式展示名：USDT 前缀 */
    public static final String PAY_LABEL_USDT_PREFIX = "USDT (";

    /** 支付方式展示名：USDT 后缀 */
    public static final String PAY_LABEL_USDT_SUFFIX = ")";

    // ==================== 管理端 Flash 提示文案 ====================

    /** 挡板模拟完成提示模板（%s 结论，%d 为真实回调入口返回的 HTTP 状态码） */
    public static final String FLASH_STUB_SIMULATED_FMT = "挡板模拟完成：%s（HTTP %d）";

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

    /** 卡密导入成功（含过滤重复统计）模板 */
    public static final String FLASH_CARDS_IMPORTED_DEDUP_FMT = "成功导入 %d 条卡密（已自动过滤重复卡密 %d 条）";

    /** 卡密修改保存成功 */
    public static final String FLASH_CARD_UPDATED = "卡密信息已更新";

    /** 卡密锁定成功 */
    public static final String FLASH_CARD_LOCKED = "卡密已锁定冻结，暂停对外出售";

    /** 卡密解锁成功 */
    public static final String FLASH_CARD_UNLOCKED = "卡密已解锁，恢复可售状态";

    /** 卡密删除成功 */
    public static final String FLASH_CARD_DELETED = "卡密已删除";

    /** 卡密批量锁定完成提示模板 */
    public static final String FLASH_CARD_BATCH_LOCKED_FMT = "批量锁定完成：成功锁定 %d 条可用卡密（跳过非可用状态 %d 条）";

    /** 卡密批量解锁完成提示模板 */
    public static final String FLASH_CARD_BATCH_UNLOCKED_FMT = "批量解锁完成：成功解锁 %d 条已锁定卡密（跳过非锁定状态 %d 条）";

    /** 卡密批量删除完成提示模板 */
    public static final String FLASH_CARD_BATCH_DELETED_FMT = "批量删除完成：成功删除 %d 条未售卡密（保护跳过已预占/已售出 %d 条）";

    /** Telegram 发货通知中的发货留言标题 */
    public static final String TG_DELIVERY_MESSAGE_TITLE = "\n\n<b>📌 发货留言：</b>\n";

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

    /** 商城基础与展示配置保存成功 */
    public static final String FLASH_STORE_SETTINGS_SAVED = "商城基础与展示配置已保存";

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

    /** Webhook Secret 为空时的保存拒绝提示（fail-closed：未配置密钥时 Telegram 推送将被全部拒绝） */
    public static final String FLASH_WEBHOOK_SECRET_REQUIRED = "Webhook Secret 不能为空：未配置密钥时 Telegram 推送将被全部拒绝，请先填写密钥再保存";

    /** 同步注册 Webhook 时 Secret 未配置的提示 */
    public static final String FLASH_WEBHOOK_SYNC_SECRET_REQUIRED = "请先设置 Webhook Secret 再同步注册 Webhook";

    /** Webhook Secret 重新生成成功提示 */
    public static final String FLASH_WEBHOOK_SECRET_REGENERATED = "Webhook Secret 已重新生成，请点击「同步注册 Webhook」使新密钥生效";

    /** USDT 回调密钥重新生成成功提示 */
    public static final String FLASH_USDT_SECRET_REGENERATED = "USDT 回调密钥已重新生成，请同步更新监听方配置";

    /** 支付配置保存成功 */
    public static final String FLASH_PAYMENT_SETTINGS_SAVED = "支付渠道配置已保存";

    /** 管理员密码更新成功 */
    public static final String FLASH_PASSWORD_UPDATED = "管理员密码已更新";

    /** 强制改密拦截器拦截管理操作时的提示：改密前不执行任何管理操作，且本次操作未生效 */
    public static final String FLASH_PASSWORD_CHANGE_REQUIRED =
            "请先修改管理员密码，之后才能使用管理功能：本次操作未执行";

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

    /** 按钮：测试支付（挡板，仅测试模式可见） */
    public static final String BTN_TEST_PAY = "🧪 测试支付";

    /** 按钮：模拟支付到账（挡板，仅测试订单可见） */
    public static final String BTN_TEST_SIMULATE = "🧪 模拟支付到账（测试）";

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

    /** 测试支付渠道选择页标题 */
    public static final String TG_TEST_CHANNEL_TITLE = "🧪 测试支付（挡板模拟）\n\n本次下单不会产生真实资金流动，订单将标记为测试订单，可随后模拟到账验证全流程。请选择要模拟的支付渠道：";

    /** 测试支付场景选择页标题模板（%s 依次为订单号、渠道名、金额） */
    public static final String TG_TEST_SCENARIO_TITLE_FMT = "🧪 模拟支付到账（挡板）\n\n订单号：<code>%s</code>\n模拟渠道：%s\n应付金额：%s\n\n请选择模拟场景：";

    /** 测试订单标识行（订单详情页） */
    public static final String TG_TEST_ORDER_NOTE = "🧪 测试订单（挡板支付，不产生真实资金）";

    /** 测试支付渠道名：USDT 模拟到账 */
    public static final String TG_TEST_CHANNEL_USDT = "🧪 USDT 模拟到账";

    /** 测试支付渠道名：第三方网关模拟通知 */
    public static final String TG_TEST_CHANNEL_GATEWAY = "🧪 第三方网关模拟通知";

    /** 测试支付渠道名：人工审核模拟通过 */
    public static final String TG_TEST_CHANNEL_MANUAL = "🧪 人工审核模拟通过";

    /** 挡板模拟结果 Toast 前缀 */
    public static final String TG_TOAST_STUB_RESULT_PREFIX = "🧪 模拟结果：";

    /** USDT 地址未配置占位提示 */
    public static final String TG_USDT_ADDRESS_UNSET = "管理员未配置地址，请联系客服";

    // ==================== Jk 对等功能：主菜单与个人卡片 ====================

    /** 主菜单按钮：商店 */
    public static final String BTN_SHOP = "🛍 商店";

    /** 主菜单按钮：钱包 */
    public static final String BTN_WALLET = "💰 钱包";

    /** 主菜单按钮：最新动态 */
    public static final String BTN_NEWS = "📰 最新动态";

    /** 主菜单按钮：邀请赚钱 */
    public static final String BTN_INVITE = "🎁 邀请赚钱";

    /** 主菜单按钮：收藏 */
    public static final String BTN_FAVORITES = "⭐ 收藏";

    /** 主菜单按钮：帮助 */
    public static final String BTN_HELP_SHORT = "❓ 帮助";

    /** 主菜单按钮：API 权限 */
    public static final String BTN_API = "🔑 API 权限";

    /** 主菜单按钮：设置 */
    public static final String BTN_SETTINGS = "⚙️ 设置";

    /** 个人卡片模板（{0}=用户 {1}=等级 {2}=余额 {3}=货币 {4}=累计消费 {5}=货币 {6}=距下一级还差文本 {7..10}=四类订单数 {11}=邀请链接） */
    public static final String TG_PROFILE_CARD_FMT = "👤 %s\n\n🏅 等级：%s\n💰 余额：%s %s\n🛒 累计消费：%s %s\n📈 距升级还差：%s\n\n📦 订单：全部 %d · 待付款 %d · 待发货 %d · 已完成 %d\n\n🔗 邀请链接：%s";

    /** 个人卡片：已达最高等级时的升级提示 */
    public static final String TG_PROFILE_CARD_MAX_LEVEL = "已达最高等级";

    /** 支付问题支持固定回复（对应 /paysupport 指令） */
    public static final String TG_PAYSUPPORT_MESSAGE = "如遇支付或退款问题，请在帮助菜单中提交工单，或直接联系客服。";

    /** 指令不存在时的静默提示（Jk 对未知指令不回复，本常量仅供日志/测试使用） */
    public static final String TG_UNKNOWN_COMMAND_IGNORED = "未知指令，已忽略";

    /** 无待取消流程时的 /cancel 回复 */
    public static final String TG_CANCEL_NO_PENDING = "当前没有进行中的操作。";

    // ==================== Jk 对等功能：钱包与充值 ====================

    /** 钱包页模板（{0}=余额 {1}=货币 {2}=等级 {3}=距下一级还差文本 {4}=累计消费 {5}=货币） */
    public static final String TG_WALLET_FMT = "💰 钱包\n\n余额：%s %s\n等级：%s\n累计消费：%s %s\n距下一级还差：%s";

    /** 充值金额越界重输模板（{0}=下限 {1}=上限） */
    public static final String TG_RECHARGE_RANGE_RETRY_FMT = "充值金额需在 %s ~ %s 之间（最多 2 位小数），请重新输入或发送 /cancel 取消。";

    /** 充值金额越界异常模板 */
    public static final String ERR_RECHARGE_AMOUNT_RANGE_FMT = "充值金额需在 %s ~ %s 之间";

    // ==================== Jk 对等功能：USDT 网络与精确金额 ====================

    /** USDT 网络选择页标题 */
    public static final String TG_USDT_NETWORK_TITLE = "🪙 🪙 加密货币支付\n请选择支付方式：";

    /** USDT 付款页模板（{0}=网络 {1}=地址 {2}=精确金额 {3}=过期分钟数 {4}=提示语） */
    public static final String TG_USDT_PAY_FMT = "🪙 USDT 支付（%s）\n\n收款地址：\n<code>%s</code>\n\n请转账精确金额：<b>%s USDT</b>\n（金额尾数用于识别您的付款，请勿四舍五入）\n\n⏰ 请在 %d 分钟内完成转账，超时订单自动取消。\n\n%s";

    /** 余额充值 USDT 付款页模板（{0}=网络 {1}=地址 {2}=精确金额 {3}=过期分钟数 {4}=提示语） */
    public static final String TG_USDT_TOPUP_PAY_FMT = "🪙 USDT 充值（%s）\n\n收款地址：\n<code>%s</code>\n\n请转账精确金额：<b>%s USDT</b>\n（金额尾数用于识别您的付款，请勿四舍五入）\n\n⏰ 请在 %d 分钟内完成转账，超时订单自动取消。\n\n%s";

    /** USDT 支付已过期提示 */
    public static final String TG_USDT_EXPIRED = "支付已取消。";

    // ==================== Jk 对等功能：邀请赚钱 ====================

    /** 邀请页模板（{0}=邀请链接 {1}=邀请人数 {2}=预估佣金 {3}=提现说明） */
    public static final String TG_INVITE_FMT = "🎁 邀请赚钱\n\n您的专属邀请链接：\n%s\n\n👥 已邀请：%d 人\n💵 预估佣金：%s %s\n\n%s";

    /** 邀请页提现说明占位（佣金规则以管理后台配置为准，待手机核对） */
    public static final String TG_INVITE_NOTE_DEFAULT = "佣金按被邀请人实付订单累计统计，具体结算规则请联系客服。";

    // ==================== Jk 对等功能：收藏 ====================

    /** 收藏页标题 */
    public static final String TG_FAVORITES_TITLE = "⭐ 我的收藏";

    /** 收藏为空提示 */
    public static final String TG_FAVORITES_EMPTY = "⭐ 我的收藏\n\n暂无收藏商品，去商店逛逛吧。";

    /** 收藏成功弹窗 */
    public static final String TG_TOAST_FAVORITE_ADDED = "已加入收藏";

    /** 取消收藏弹窗 */
    public static final String TG_TOAST_FAVORITE_REMOVED = "已取消收藏";

    // ==================== Jk 对等功能：最新动态 ====================

    /** 最新动态页标题 */
    public static final String TG_NEWS_TITLE = "📰 最新动态";

    /** 最新动态为空提示 */
    public static final String TG_NEWS_EMPTY = "📰 最新动态\n\n暂无公告。";

    /** 库存营销文案：仅剩 N 件 */
    public static final String TG_ONLY_LEFT_FMT = "⚠️ Only %d left in stock!";

    /** 库存营销文案：已售罄 */
    public static final String TG_OUT_OF_STOCK = "❌ Out of stock";

    // ==================== Jk 对等功能：工单客服 ====================

    /** /help 第一步提问 */
    public static final String TG_TICKET_ASK_SUBJECT = "这是关于什么的？";

    /** /help 第二步提问 */
    public static final String TG_TICKET_ASK_DESCRIPTION = "请用一条消息描述问题。";

    /** 工单创建成功模板（{0}=工单号） */
    public static final String TG_TICKET_CREATED_FMT = "✅ 工单 %s 已创建，我们会在这里回复你。";

    /** 工单主题为空提示 */
    public static final String TG_TICKET_SUBJECT_REQUIRED = "请先输入工单主题（例如：支付问题），或发送 /cancel 取消。";

    /** 工单描述为空提示 */
    public static final String TG_TICKET_DESCRIPTION_REQUIRED = "请用一条消息描述问题，或发送 /cancel 取消。";

    /** 工单不存在提示 */
    public static final String TG_TICKET_NOT_FOUND = "工单不存在或无权查看。";

    /** 工单已关闭提示 */
    public static final String TG_TICKET_CLOSED_MSG = "该工单已关闭，如需继续请新建工单。";

    /** 工单追问提示 */
    public static final String TG_TICKET_ASK_FOLLOWUP = "请发送要补充的内容，或发送 /cancel 取消。";

    /** 工单追问已发送提示 */
    public static final String TG_TICKET_FOLLOWUP_SENT = "已发送给客服，请等待回复。";

    /** 客服回复推送模板（{0}=工单号 {1}=回复内容） */
    public static final String TG_TICKET_ADMIN_REPLY_FMT = "💬 工单 %s 有新回复：\n\n%s";

    /** 工单号前缀 */
    public static final String TICKET_NO_PREFIX = "#";

    /** 工单号随机字符表 */
    public static final String TICKET_NO_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

    /** 工单号随机部分长度 */
    public static final int TICKET_NO_RANDOM_LENGTH = 8;

    /** 工单往来发言方：用户 */
    public static final String TICKET_AUTHOR_USER = "USER";

    /** 工单往来发言方：客服 */
    public static final String TICKET_AUTHOR_ADMIN = "ADMIN";

    /** 按钮：查看我的工单 */
    public static final String BTN_MY_TICKETS = "🎫 我的工单";

    /** 按钮：提交工单 */
    public static final String BTN_TICKET_NEW = "🎫 提交工单";

    /** 按钮：追问 */
    public static final String BTN_TICKET_FOLLOWUP = "💬 追问";

    /** 按钮：关闭工单 */
    public static final String BTN_TICKET_CLOSE = "🔒 关闭工单";

    // ==================== Jk 对等功能：多语言 ====================

    /** 语言选择页标题 */
    public static final String TG_LANGUAGE_TITLE = "🌐 请选择语言 / Please choose your language:";

    /** 语言切换成功模板（{0}=语言名称） */
    public static final String TG_LANGUAGE_SET_FMT = "语言已切换为：%s";

    /** 默认语言代码 */
    public static final String DEFAULT_LANGUAGE_CODE = "zh-Hans";

    // ==================== Jk 对等功能：API 权限 ====================

    /** API 权限页模板（{0}=文档地址 {1}=密钥列表或空提示） */
    public static final String TG_API_PAGE_FMT = "🔑 API 权限\n\n分销商 API 文档：%s\n\n%s";

    /** API 密钥列表为空提示 */
    public static final String TG_API_NO_KEYS = "暂无 API 密钥，点击下方按钮生成。";

    /** API 密钥生成成功模板（{0}=密钥原文，仅展示一次） */
    public static final String TG_API_KEY_CREATED_FMT = "✅ API 密钥已生成，请妥善保存（仅展示一次）：\n<code>%s</code>";

    /** API 密钥停用成功弹窗 */
    public static final String TG_TOAST_API_KEY_REVOKED = "密钥已停用";

    /** API 密钥名称输入提示 */
    public static final String TG_API_ASK_KEY_NAME = "请为新密钥输入一个备注名称（例如：我的店铺），或发送 /cancel 取消。";

    /** 按钮：生成 API 密钥 */
    public static final String BTN_API_KEY_CREATE = "➕ 生成 API 密钥";

    /** 按钮：停用密钥 */
    public static final String BTN_API_KEY_REVOKE = "🚫 停用";

    /** 分销商 API 密钥前缀 */
    public static final String RESELLER_KEY_PREFIX = "tgk_";

    /** 分销商 API 密钥随机部分长度（十六进制字符数） */
    public static final int RESELLER_KEY_RANDOM_HEX_LENGTH = 32;

    /** 分销商 API 密钥展示前缀长度（仅存固定前缀 tgk_ 共 4 字符，不含密钥随机部分，避免泄露密钥信息，见 M3） */
    public static final int RESELLER_KEY_DISPLAY_PREFIX_LENGTH = 4;

    /** 分销商 API 密钥请求头 */
    public static final String RESELLER_KEY_HEADER = "X-Reseller-Key";

    /** 分销商 API 密钥缺失提示 */
    public static final String ERR_RESELLER_KEY_REQUIRED = "missing reseller api key";

    /** 分销商 API 密钥无效提示 */
    public static final String ERR_RESELLER_KEY_INVALID = "invalid reseller api key";

    /** 分销商 API 未启用提示 */
    public static final String ERR_RESELLER_DISABLED = "reseller api is disabled";

    // ==================== Jk 对等功能：设置页 ====================

    /** 设置页模板（{0}=当前语言 {1}=通知开关状态） */
    public static final String TG_SETTINGS_FMT = "⚙️ 设置\n\n🌐 语言：%s\n🔔 公告通知：%s";

    /** 通知已开启 */
    public static final String TG_NOTIFICATIONS_ON = "已开启";

    /** 通知已关闭 */
    public static final String TG_NOTIFICATIONS_OFF = "已关闭";

    /** 按钮：切换通知开关 */
    public static final String BTN_TOGGLE_NOTIFICATIONS = "🔔 切换公告通知";

    /** 按钮：切换语言 */
    public static final String BTN_CHANGE_LANGUAGE = "🌐 切换语言";

    // ==================== Jk 对等功能：供应商代发 ====================

    /** 供应商代发货通知文案 */
    public static final String TG_SUPPLIER_DELIVERED = "供应商已完成你的订单";

    /** 供应商代发货待处理文案 */
    public static final String TG_SUPPLIER_PENDING = "供应商正在处理你的订单，请稍候";

    // ==================== 管理端 Flash 提示文案（新增） ====================

    /** 一键导入测试数据结果提示模板（新建数，跳过数） */
    public static final String FLASH_DEMO_IMPORT_FMT = "测试数据导入完成：新建 %d 个商品，跳过 %d 个（已存在）";

    /** 会员与邀请配置保存成功 */
    public static final String FLASH_MEMBERSHIP_SETTINGS_SAVED = "会员等级与邀请返利配置已保存";

    /** 工单回复成功 */
    public static final String FLASH_TICKET_REPLIED = "已回复工单并通知用户";

    /** 工单关闭成功 */
    public static final String FLASH_TICKET_CLOSED = "工单已关闭";

    /** 公告保存成功 */
    public static final String FLASH_ANNOUNCEMENT_SAVED = "公告已保存";

    /** 公告删除成功 */
    public static final String FLASH_ANNOUNCEMENT_DELETED = "公告已删除";

    /** 公告广播成功模板（{0}=成功数 {1}=总数） */
    public static final String FLASH_ANNOUNCEMENT_PUBLISHED_FMT = "公告已推送至 %d / %d 位用户";

    /** 公告回复内容为空 */
    public static final String ERR_TICKET_REPLY_REQUIRED = "回复内容不能为空";

    /** 公告标题或内容为空 */
    public static final String ERR_ANNOUNCEMENT_REQUIRED = "公告标题与内容不能为空";

    /** 公告不存在异常前缀 */
    public static final String ERR_ANNOUNCEMENT_NOT_FOUND = "公告不存在: ";

    // ==================== Web 前台商城提示与校验文案 ====================

    /** Web 下单邮箱无效提示 */
    public static final String ERR_WEB_EMAIL_INVALID = "请输入有效的联系邮箱（用于查询订单与找回卡密）";

    /** Web 订单查询密码长度不合法提示 */
    public static final String ERR_WEB_QUERY_PASSWORD_INVALID = "请设置 6 ~ 64 位的订单查询密码（用于后续查单与提取卡密）";

    /** Web 买家备注超长提示 */
    public static final String ERR_WEB_BUYER_NOTE_TOO_LONG = "买家备注长度不能超过 300 个字符";

    /** Web 未选择支付方式提示 */
    public static final String ERR_WEB_PAY_OPTION_REQUIRED = "请选择一种可用的支付方式";

    /** Web 未勾选下单前确认书提示 */
    public static final String ERR_WEB_AGREEMENT_REQUIRED = "请先逐条阅读并勾选「下单前确认书」";

    /** Web 游客查单邮箱或密码不匹配提示 */
    public static final String ERR_WEB_ORDER_VERIFY_FAILED = "邮箱或订单查询密码不正确，请核对后重试";

    /** Web 游客查单密码输错锁定提示 */
    public static final String ERR_WEB_LOOKUP_LOCKED = "订单密码连续验证失败次数过多，请 15 分钟后再试";

    /** Web 未授权操作订单提示 */
    public static final String ERR_WEB_ORDER_UNAUTHORIZED = "请先验证下单邮箱与订单查询密码后再操作此订单";

    /** Web 购物车为空提示 */
    public static final String ERR_WEB_CART_EMPTY = "购物车暂无商品，请先去商店挑选会员卡";

    /** Web 购物车种类超限提示 */
    public static final String ERR_WEB_CART_LIMIT_EXCEEDED = "购物车商品种类已达上限（最多 20 种），请先结算或清理";

    /** Web 加入购物车成功提示 */
    public static final String FLASH_WEB_CART_ADDED = "已加入购物车";

    /** Web 更新购物车数量成功提示 */
    public static final String FLASH_WEB_CART_UPDATED = "购物车商品数量已更新";

    /** Web 移除购物车商品成功提示 */
    public static final String FLASH_WEB_CART_REMOVED = "已从购物车移除该商品";

    /** Web 清空购物车成功提示 */
    public static final String FLASH_WEB_CART_CLEARED = "购物车已清空";

    /** Web 订单创建成功提示 */
    public static final String FLASH_WEB_ORDER_CREATED = "订单已锁定库存，请按下方指引完成支付";

    /** Web 订单验证解锁成功提示 */
    public static final String FLASH_WEB_ORDER_UNLOCKED = "身份验证通过，已为您展示订单详情";

    /** Web 提交付款凭证成功提示 */
    public static final String FLASH_WEB_PROOF_SUBMITTED = "付款凭证已提交，客服核实到账后将立即为您发货";

    /** Web 买家主动取消订单成功提示 */
    public static final String FLASH_WEB_ORDER_CANCELLED = "订单已取消，预占库存已释放";

    /** Web 订单写入管理员备注栏的买家备注前缀 */
    public static final String REMARK_WEB_BUYER_NOTE_PREFIX = "[Web买家备注] ";

    /** Web 商城写接口缺少防跨站请求头提示 */
    public static final String ERR_WEB_CSRF_HEADER_REQUIRED = "非法跨站请求，请从官方商城页面重新发起操作";

    // ==================== Web 会员认证、个人中心与礼品卡提示文案 ====================

    /** Web 未登录拦截提示（严格限制游客仅可浏览预览） */
    public static final String ERR_WEB_LOGIN_REQUIRED = "请先登录会员账号后再执行加购、下单或进入个人中心";

    /** Web 注册邮箱已存在提示 */
    public static final String ERR_WEB_EMAIL_ALREADY_REGISTERED = "该邮箱已注册账号，请直接登录";

    /** Web 登录邮箱或密码错误统一提示（不暴露邮箱是否存在） */
    public static final String ERR_WEB_LOGIN_INVALID_CREDENTIALS = "邮箱或登录密码错误，请核对后重试";

    /** Web 登录尝试次数过多锁定提示 */
    public static final String ERR_WEB_AUTH_LOCKED = "连续失败次数过多，账号登录保护已触发，请 15 分钟后再试";

    /** Web 账号已被封禁提示 */
    public static final String ERR_WEB_ACCOUNT_BANNED = "当前账号已被限制登录或交易，如有疑问请联系客服";

    /** Web 登录密码长度不合法提示 */
    public static final String ERR_WEB_PASSWORD_LENGTH_INVALID = "密码长度须为 6 ~ 64 个字符";

    /** Web 修改密码原密码不正确提示 */
    public static final String ERR_WEB_OLD_PASSWORD_MISMATCH = "当前密码输入不正确";

    /** Web 昵称长度不合法提示 */
    public static final String ERR_WEB_NICKNAME_INVALID = "请输入 1 ~ 40 个字符的有效昵称";

    /** Web 邮箱验证码未开启提示 */
    public static final String ERR_WEB_SMTP_NOT_ENABLED = "当前站点未开启邮件验证码服务，找回密码请联系客服处理";

    /** Web 邮箱验证码发送过于频繁提示 */
    public static final String ERR_WEB_EMAIL_CODE_COOLDOWN = "验证码发送过于频繁，请稍候 60 秒再试";

    /** Web 邮箱验证码无效或已过期提示 */
    public static final String ERR_WEB_EMAIL_CODE_INVALID = "邮箱验证码不正确或已过期，请重新获取";

    /** Web 找回密码目标账号不存在提示 */
    public static final String ERR_WEB_ACCOUNT_NOT_FOUND = "未找到该邮箱对应的注册账号";

    /** Web 邮件发送失败提示 */
    public static final String ERR_WEB_SMTP_SEND_FAILED_PREFIX = "邮件发送失败，请检查 SMTP 配置：";

    /** SMTP 配置不完整提示 */
    public static final String ERR_SMTP_CONFIG_INCOMPLETE = "启用 SMTP 前请完整填写服务器地址、端口、登录账号与授权码";

    /** 礼品卡卡密为空或不存在提示 */
    public static final String ERR_GIFT_CARD_INVALID = "礼品卡卡密无效，请核对后重试";

    /** 礼品卡已被兑换提示 */
    public static final String ERR_GIFT_CARD_ALREADY_REDEEMED = "该礼品卡已被兑换使用，不可重复兑换";

    /** 礼品卡已被停用提示 */
    public static final String ERR_GIFT_CARD_DISABLED = "该礼品卡已作废失效";

    /** 后台制卡面额不合法提示 */
    public static final String ERR_GIFT_CARD_AMOUNT_INVALID = "礼品卡面额必须大于 0 且最多保留 2 位小数";

    /** 后台制卡张数不合法提示 */
    public static final String ERR_GIFT_CARD_COUNT_INVALID = "单次生成张数须在 1 ~ 200 张之间";

    /** API 对接尚未开通提示 */
    public static final String ERR_WEB_API_NOT_ENABLED = "请先在个人中心「API 对接」页面点击开通权限";

    /** 工单主题或内容为空提示 */
    public static final String ERR_WEB_TICKET_CONTENT_REQUIRED = "请填写工单主题与详细问题描述";

    /** 工单不存在或无权访问提示 */
    public static final String ERR_WEB_TICKET_NOT_FOUND = "工单不存在或无权访问";

    /** 工单已关闭不可追问提示 */
    public static final String ERR_WEB_TICKET_CLOSED = "该工单已关闭，如需帮助请提交新工单";

    /** Web 注册成功提示 */
    public static final String FLASH_WEB_REGISTER_SUCCESS = "账号注册成功，欢迎来到 ";

    /** Web 登录成功提示 */
    public static final String FLASH_WEB_LOGIN_SUCCESS = "登录成功，欢迎回来";

    /** Web 退出登录成功提示 */
    public static final String FLASH_WEB_LOGOUT_SUCCESS = "已安全退出登录";

    /** Web 验证码已发送提示 */
    public static final String FLASH_WEB_EMAIL_CODE_SENT = "6 位验证码已发送至您的邮箱，10 分钟内有效";

    /** Web 密码重置成功提示 */
    public static final String FLASH_WEB_PASSWORD_RESET_SUCCESS = "登录密码已重置，请使用新密码登录";

    /** Web 密码修改成功提示 */
    public static final String FLASH_WEB_PASSWORD_CHANGED = "登录密码修改成功";

    /** Web 个人资料保存成功提示 */
    public static final String FLASH_WEB_PROFILE_SAVED = "个人资料已更新";

    /** Web 推广返利开通成功提示 */
    public static final String FLASH_WEB_AFFILIATE_ENABLED = "推广返利已开通，快去复制专属推广链接吧";

    /** Web API 对接开通成功提示 */
    public static final String FLASH_WEB_API_ENABLED = "API 对接权限已开通，您现在可以生成密钥";

    /** Web 礼品卡兑换成功提示模板（面额，币种） */
    public static final String FLASH_GIFT_CARD_REDEEMED_FMT = "兑换成功！已充入钱包余额 %s %s";

    /** 礼品卡兑换余额流水备注前缀 */
    public static final String REMARK_GIFT_CARD_REDEEM_PREFIX = "兑换礼品卡 ";

    /** Telegram 绑定网页账号余额合并备注 */
    public static final String REMARK_TG_BIND_MERGE = "绑定 Web 商城账号合并历史钱包余额";

    /** 后台 SMTP 配置保存成功提示 */
    public static final String FLASH_SMTP_SETTINGS_SAVED = "SMTP 邮件发信配置已保存";

    /** 后台 SMTP 测试邮件发送成功提示模板 */
    public static final String FLASH_SMTP_TEST_SENT_FMT = "测试邮件已成功发送至 %s";

    /** 后台批量生成礼品卡成功提示模板 */
    public static final String FLASH_GIFT_CARDS_GENERATED_FMT = "已成功生成 %d 张面额 %s 的礼品卡";

    /** 后台作废礼品卡成功提示 */
    public static final String FLASH_GIFT_CARD_DISABLED = "礼品卡已作废停用";

    /** 注册验证码邮件主题模板 */
    public static final String MAIL_SUBJECT_REGISTER_FMT = "【%s】用户注册邮箱验证码";

    /** 找回密码验证码邮件主题模板 */
    public static final String MAIL_SUBJECT_RESET_FMT = "【%s】找回密码邮箱验证码";

    /** 验证码邮件正文模板（品牌名，用途名，6位验证码，有效分钟数） */
    public static final String MAIL_BODY_CODE_FMT = "您好！\n\n您正在【%s】进行%s操作。\n您的验证码为：%s\n\n该验证码 %d 分钟内有效，请勿泄露给他人。如非本人操作请忽略本邮件。";

    /** SMTP 测试邮件主题模板 */
    public static final String MAIL_SUBJECT_TEST_FMT = "【%s】SMTP 邮件通道连通性测试";

    /** SMTP 测试邮件正文 */
    public static final String MAIL_BODY_TEST = "恭喜！您的商城 SMTP 邮件发送服务配置正常，注册与找回密码验证码可正常投递。";

    /** Telegram 绑定码为空或格式无效回复 */
    public static final String TG_BIND_USAGE_MSG = "🔗 请在网页端「个人中心 -> 安全中心」获取一次性绑定码，然后发送：\n<code>/bind 绑定码</code>";

    /** Telegram 绑定码无效或过期回复 */
    public static final String TG_BIND_INVALID_MSG = "❌ 绑定码无效或已过期，请回到网页端「安全中心」重新生成绑定码。";

    /** Telegram 账号已被其他网页账号绑定冲突提示 */
    public static final String TG_BIND_CONFLICT_MSG = "⚠️ 您当前的 Telegram 账号已绑定过其他商城账号，不可重复绑定。";

    /** Telegram 绑定成功回复模板（邮箱） */
    public static final String TG_BIND_SUCCESS_FMT = "✅ 绑定成功！您的 Telegram 账号已与商城会员 <code>%s</code> 打通，余额、订单与发货通知已实时同步。";

    /** Web 人机安全验证未完成提示 */
    public static final String ERR_WEB_CAPTCHA_REQUIRED = "请先完成人机安全验证后再提交";

    /** Web 人机安全验证未通过或已过期提示 */
    public static final String ERR_WEB_CAPTCHA_FAILED = "人机安全验证未通过或已失效，请刷新验证后重试";

    /** 后台启用 Turnstile 时缺少密钥提示 */
    public static final String ERR_TURNSTILE_CONFIG_INCOMPLETE = "切换至 Cloudflare Turnstile 模式前，请完整填写 Site Key 与 Secret Key";

    /** 后台人机验证配置保存成功提示 */
    public static final String FLASH_CAPTCHA_SETTINGS_SAVED = "人机验证与防刷策略配置已保存并热生效";

    /** 加密摘要算法不可用提示 */
    public static final String ERR_CRYPTO_UNAVAILABLE = "加密摘要算法不可用";

    // ==================== 多渠道售后客服与二维码配置提示文案 ====================

    /** 后台售后与客服配置保存成功提示 */
    public static final String FLASH_SUPPORT_SETTINGS_SAVED = "售后与客服联系方式配置已保存并实时生效";

    /** 客服二维码图片超出大小限制提示 */
    public static final String ERR_SUPPORT_QRCODE_TOO_LARGE = "上传失败：单张客服二维码图片大小不能超过 2MB";

    /** 客服二维码图片格式不合法提示 */
    public static final String ERR_SUPPORT_QRCODE_FORMAT_INVALID = "上传失败：仅支持上传 PNG、JPG、WEBP 或 GIF 格式的真实图片文件";

    /** 客服二维码磁盘写入失败提示 */
    public static final String ERR_SUPPORT_QRCODE_SAVE_FAILED = "客服二维码图片保存失败，请检查数据目录写入权限";

    /** 客服账号长度超限提示 */
    public static final String ERR_SUPPORT_ACCOUNT_TOO_LONG = "客服账号长度不能超过 120 个字符";

    /** 售后补充说明长度超限提示 */
    public static final String ERR_SUPPORT_NOTE_TOO_LONG = "Web 售后补充说明长度不能超过 500 个字符";

    /** Telegram 机器人内联按钮：直达联系 Telegram 客服 */
    public static final String BTN_TG_SUPPORT_DIRECT = "✈️ 联系 Telegram 客服";

    /** Telegram 机器人内联按钮：查看 Telegram 客服二维码 */
    public static final String BTN_TG_SUPPORT_QRCODE = "📱 查看 Telegram 客服二维码";

    /** Telegram 帮助页客服区块标题（仅暴露 Telegram 联系方式） */
    public static final String TG_SUPPORT_SECTION_TITLE = "\n\n<b>✈️ Telegram 客服：</b>";

    /** Telegram 帮助页客服账号展示行模板 */
    public static final String TG_SUPPORT_ACCOUNT_LINE_FMT = "\n账号：<code>%s</code>";

    /** Telegram 帮助页已配二维码提示行 */
    public static final String TG_SUPPORT_QR_READY_LINE = "\n二维码：点击下方按钮获取二维码扫码联系";

    /** Telegram 发送客服二维码图片时的说明标题 */
    public static final String TG_SUPPORT_QR_CAPTION_TITLE = "<b>✈️ Telegram 官方客服二维码</b>";

    /** Telegram 客服二维码未配置或已关闭时的回调提示 */
    public static final String TG_SUPPORT_QR_NOT_CONFIGURED = "当前未开启或未上传 Telegram 客服二维码";

    /** Telegram 欢迎语中未配置客服账号时的自然兜底称呼 */
    public static final String TG_SUPPORT_FALLBACK_WORD = "客服";

    /** Telegram /paysupport 追加的 Telegram 客服账号模板 */
    public static final String TG_PAYSUPPORT_TG_SUFFIX_FMT = "\n\n✈️ Telegram 客服：<code>%s</code>";

    /** Telegram /paysupport 仅配置了二维码时的追加提示 */
    public static final String TG_PAYSUPPORT_TG_QR_HINT = "\n\n✈️ 请点击下方按钮获取 Telegram 客服二维码联系处理。";

    /** Web 商城兼容文本摘要分隔符 */
    public static final String WEB_SUPPORT_SUMMARY_SEP = " / ";

    /** Web 商城仅配置二维码时的摘要文案后缀 */
    public static final String WEB_SUPPORT_QR_ONLY_DESC = "扫码联系";

    /** Web 商城未配置任何人工渠道时的兜底说明 */
    public static final String WEB_SUPPORT_UNCONFIGURED_FALLBACK = "请通过「个人中心 · 售后工单」提交咨询，客服将尽快为您处理";
}
