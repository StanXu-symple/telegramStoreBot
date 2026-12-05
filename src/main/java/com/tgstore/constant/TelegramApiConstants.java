package com.tgstore.constant;

import java.util.List;

/**
 * Telegram Bot HTTP API 方法名、请求头、字段键与网络参数常量类。
 */
public final class TelegramApiConstants {

    private TelegramApiConstants() {
    }

    /** Telegram Bot API 默认根地址 */
    public static final String DEFAULT_API_BASE_URL = "https://api.telegram.org";

    /** Bot API URL 路径前缀 */
    public static final String BOT_PATH_PREFIX = "/bot";

    /** Webhook 请求头中的密钥验签字段 */
    public static final String HEADER_SECRET_TOKEN = "X-Telegram-Bot-Api-Secret-Token";

    // ==================== Telegram Bot API 方法名 ====================

    /** 发送消息方法 */
    public static final String METHOD_SEND_MESSAGE = "sendMessage";

    /** 发送图片方法（支持 multipart/form-data 上传二维码） */
    public static final String METHOD_SEND_PHOTO = "sendPhoto";

    /** 编辑文本消息方法 */
    public static final String METHOD_EDIT_MESSAGE_TEXT = "editMessageText";

    /** 应答按钮回调方法 */
    public static final String METHOD_ANSWER_CALLBACK_QUERY = "answerCallbackQuery";

    /** 注册 Webhook 方法 */
    public static final String METHOD_SET_WEBHOOK = "setWebhook";

    /** 解绑 Webhook 方法 */
    public static final String METHOD_DELETE_WEBHOOK = "deleteWebhook";

    /** 查询 Webhook 状态方法 */
    public static final String METHOD_GET_WEBHOOK_INFO = "getWebhookInfo";

    /** 查询机器人基础信息方法 */
    public static final String METHOD_GET_ME = "getMe";

    // ==================== 请求与响应 JSON 字段键 ====================

    /** 会话 ID 字段 */
    public static final String FIELD_CHAT_ID = "chat_id";

    /** 消息 ID 字段 */
    public static final String FIELD_MESSAGE_ID = "message_id";

    /** 文本内容字段 */
    public static final String FIELD_TEXT = "text";

    /** 图片文件字段 */
    public static final String FIELD_PHOTO = "photo";

    /** 图片附带说明文字字段 */
    public static final String FIELD_CAPTION = "caption";

    /** 文本解析模式字段 */
    public static final String FIELD_PARSE_MODE = "parse_mode";

    /** 禁用链接预览字段 */
    public static final String FIELD_DISABLE_WEB_PAGE_PREVIEW = "disable_web_page_preview";

    /** 回复键盘字段 */
    public static final String FIELD_REPLY_MARKUP = "reply_markup";

    /** 回调查询 ID 字段 */
    public static final String FIELD_CALLBACK_QUERY_ID = "callback_query_id";

    /** 回调弹窗提示标识字段 */
    public static final String FIELD_SHOW_ALERT = "show_alert";

    /** Webhook 地址字段 */
    public static final String FIELD_URL = "url";

    /** Webhook 密钥字段 */
    public static final String FIELD_SECRET_TOKEN = "secret_token";

    /** 允许接收的更新类型字段 */
    public static final String FIELD_ALLOWED_UPDATES = "allowed_updates";

    /** 是否丢弃积压更新字段 */
    public static final String FIELD_DROP_PENDING_UPDATES = "drop_pending_updates";

    /** 机器人用户名返回字段 */
    public static final String FIELD_USERNAME = "username";

    /** Webhook 响应成功标识键 */
    public static final String FIELD_OK = "ok";

    /** Webhook 响应错误码键 */
    public static final String FIELD_ERROR = "error";

    /** Webhook 密钥错误码 */
    public static final String ERROR_INVALID_SECRET_TOKEN = "invalid_secret_token";

    /** HTML 消息解析模式 */
    public static final String PARSE_MODE_HTML = "HTML";

    /** Telegram 消息内容未变化错误关键字（用于幂等忽略） */
    public static final String ERR_MESSAGE_NOT_MODIFIED = "message is not modified";

    /** 默认订阅的 Telegram 更新事件类型列表 */
    public static final List<String> ALLOWED_UPDATE_TYPES = List.of("message", "callback_query");

    /** HTTP 连接超时时间（秒） */
    public static final int CONNECT_TIMEOUT_SECONDS = 10;

    /** HTTP 读取超时时间（秒） */
    public static final int READ_TIMEOUT_SECONDS = 15;

    /** 默认 HTTP 代理端口 */
    public static final int DEFAULT_PROXY_PORT = 7890;

    /** HTTP 400 状态码 */
    public static final int HTTP_BAD_REQUEST = 400;

    /** HTTP 500 状态码 */
    public static final int HTTP_INTERNAL_ERROR = 500;
}
