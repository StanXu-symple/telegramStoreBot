package com.tgstore.telegram;

import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.constant.TelegramApiConstants;
import com.tgstore.service.SystemSettingService;
import com.tgstore.service.TelegramNotifier;
import com.tgstore.telegram.TelegramDtos.InlineKeyboardMarkup;
import com.tgstore.telegram.TelegramDtos.TelegramApiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.net.InetSocketAddress;
import java.net.Proxy;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Telegram Bot API HTTP 客户端封装服务。
 * <p>动态读取数据库中的 Bot Token 与可选 HTTP 代理配置，支持后台热更新生效。</p>
 */
@Service
public class TelegramApiClient implements TelegramNotifier {

    private static final Logger log = LoggerFactory.getLogger(TelegramApiClient.class);

    /** 对外发送类调用的节流锁（sendMessage / editMessageText 共用） */
    private final Object throttleLock = new Object();

    /** 上一次对外发送类调用完成的时间戳（毫秒） */
    private long lastSendAtMillis = 0L;

    private final SystemSettingService settingService;
    private final String apiBaseUrl;

    public TelegramApiClient(SystemSettingService settingService,
                             @Value("${app.telegram.api-base-url:" + TelegramApiConstants.DEFAULT_API_BASE_URL + "}") String apiBaseUrl) {
        this.settingService = settingService;
        this.apiBaseUrl = apiBaseUrl.endsWith("/") ? apiBaseUrl.substring(0, apiBaseUrl.length() - 1) : apiBaseUrl;
    }

    /**
     * 向指定 Telegram 用户推送 HTML 通知消息。
     *
     * @param telegramChatId 用户会话 ID
     * @param htmlMessage    HTML 文本内容
     */
    @Override
    public void notifyUser(Long telegramChatId, String htmlMessage) {
        // Web 端免登游客采用负数虚拟 telegramId，跳过向 Telegram API 推送私聊通知
        if (telegramChatId == null || telegramChatId <= 0L || htmlMessage == null || htmlMessage.isBlank()) {
            return;
        }
        sendMessage(telegramChatId, htmlMessage, null);
    }

    /**
     * 发送新消息（支持附带 Inline Keyboard）。
     *
     * @param chatId      会话 ID
     * @param htmlText    HTML 格式消息正文
     * @param replyMarkup 可选内联键盘
     * @return Telegram API 响应
     */
    public TelegramApiResponse sendMessage(Long chatId, String htmlText, InlineKeyboardMarkup replyMarkup) {
        throttleOutgoing();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put(TelegramApiConstants.FIELD_CHAT_ID, chatId);
        body.put(TelegramApiConstants.FIELD_TEXT, htmlText);
        body.put(TelegramApiConstants.FIELD_PARSE_MODE, TelegramApiConstants.PARSE_MODE_HTML);
        body.put(TelegramApiConstants.FIELD_DISABLE_WEB_PAGE_PREVIEW, true);
        if (replyMarkup != null) {
            body.put(TelegramApiConstants.FIELD_REPLY_MARKUP, replyMarkup);
        }
        return postMethod(TelegramApiConstants.METHOD_SEND_MESSAGE, body);
    }

    /**
     * 通过 multipart/form-data 向指定会话发送二进制图片消息（用于推送 Telegram 客服二维码图片）。
     *
     * @param chatId      会话 ID
     * @param photoBytes  图片字节数组
     * @param filename    图片文件名（如 telegram-xxx.png）
     * @param contentType 图片 MIME 类型
     * @param htmlCaption 可选 HTML 格式图片标题说明
     * @return Telegram API 响应
     */
    public TelegramApiResponse sendPhoto(Long chatId,
                                         byte[] photoBytes,
                                         String filename,
                                         String contentType,
                                         String htmlCaption) {
        throttleOutgoing();
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add(TelegramApiConstants.FIELD_CHAT_ID, String.valueOf(chatId));

        HttpHeaders fileHeaders = new HttpHeaders();
        fileHeaders.setContentType(MediaType.parseMediaType(contentType));
        ByteArrayResource resource = new ByteArrayResource(photoBytes) {
            @Override
            public String getFilename() {
                return filename;
            }
        };
        form.add(TelegramApiConstants.FIELD_PHOTO, new HttpEntity<>(resource, fileHeaders));

        if (htmlCaption != null && !htmlCaption.isBlank()) {
            form.add(TelegramApiConstants.FIELD_CAPTION, htmlCaption);
            form.add(TelegramApiConstants.FIELD_PARSE_MODE, TelegramApiConstants.PARSE_MODE_HTML);
        }
        return postMultipartMethod(TelegramApiConstants.METHOD_SEND_PHOTO, form);
    }

    /**
     * 原地编辑已有消息文本与按钮；若消息无法编辑则自动降级为发送新消息。
     *
     * @param chatId      会话 ID
     * @param messageId   待编辑消息 ID
     * @param htmlText    HTML 格式消息正文
     * @param replyMarkup 可选内联键盘
     * @return Telegram API 响应
     */
    public TelegramApiResponse editMessageText(Long chatId, Long messageId, String htmlText, InlineKeyboardMarkup replyMarkup) {
        throttleOutgoing();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put(TelegramApiConstants.FIELD_CHAT_ID, chatId);
        body.put(TelegramApiConstants.FIELD_MESSAGE_ID, messageId);
        body.put(TelegramApiConstants.FIELD_TEXT, htmlText);
        body.put(TelegramApiConstants.FIELD_PARSE_MODE, TelegramApiConstants.PARSE_MODE_HTML);
        body.put(TelegramApiConstants.FIELD_DISABLE_WEB_PAGE_PREVIEW, true);
        if (replyMarkup != null) {
            body.put(TelegramApiConstants.FIELD_REPLY_MARKUP, replyMarkup);
        }
        TelegramApiResponse resp = postMethod(TelegramApiConstants.METHOD_EDIT_MESSAGE_TEXT, body);
        if (!resp.ok() && resp.description() != null
                && !resp.description().contains(TelegramApiConstants.ERR_MESSAGE_NOT_MODIFIED)) {
            return sendMessage(chatId, htmlText, replyMarkup);
        }
        return resp;
    }

    /**
     * 应答 Inline Keyboard 按钮点击回调，消除客户端加载动画。
     *
     * @param callbackQueryId 回调查询 ID
     * @param text            可选轻提示/弹窗文案
     * @param showAlert       是否以模态弹窗展示
     * @return Telegram API 响应
     */
    public TelegramApiResponse answerCallbackQuery(String callbackQueryId, String text, boolean showAlert) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put(TelegramApiConstants.FIELD_CALLBACK_QUERY_ID, callbackQueryId);
        if (text != null && !text.isBlank()) {
            body.put(TelegramApiConstants.FIELD_TEXT, text);
        }
        body.put(TelegramApiConstants.FIELD_SHOW_ALERT, showAlert);
        return postMethod(TelegramApiConstants.METHOD_ANSWER_CALLBACK_QUERY, body);
    }

    /**
     * 向 Telegram 注册 Webhook 地址及防伪造 Secret Token。
     *
     * @param webhookUrl  公网 HTTPS Webhook 地址
     * @param secretToken 验签密钥
     * @return Telegram API 响应
     */
    public TelegramApiResponse setWebhook(String webhookUrl, String secretToken) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put(TelegramApiConstants.FIELD_URL, webhookUrl);
        if (secretToken != null && !secretToken.isBlank()) {
            body.put(TelegramApiConstants.FIELD_SECRET_TOKEN, secretToken);
        }
        body.put(TelegramApiConstants.FIELD_ALLOWED_UPDATES, TelegramApiConstants.ALLOWED_UPDATE_TYPES);
        body.put(TelegramApiConstants.FIELD_DROP_PENDING_UPDATES, false);
        return postMethod(TelegramApiConstants.METHOD_SET_WEBHOOK, body);
    }

    /**
     * 解绑当前机器人的 Webhook 配置。
     *
     * @param dropPendingUpdates 是否丢弃积压更新
     * @return Telegram API 响应
     */
    public TelegramApiResponse deleteWebhook(boolean dropPendingUpdates) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put(TelegramApiConstants.FIELD_DROP_PENDING_UPDATES, dropPendingUpdates);
        return postMethod(TelegramApiConstants.METHOD_DELETE_WEBHOOK, body);
    }

    /**
     * 查询 Telegram 侧当前 Webhook 状态详情。
     *
     * @return Telegram API 响应
     */
    public TelegramApiResponse getWebhookInfo() {
        return postMethod(TelegramApiConstants.METHOD_GET_WEBHOOK_INFO, Map.of());
    }

    /**
     * 获取机器人自身档案信息（用于校验 Token 与自动同步用户名）。
     *
     * @return Telegram API 响应
     */
    public TelegramApiResponse getMe() {
        return postMethod(TelegramApiConstants.METHOD_GET_ME, Map.of());
    }

    /**
     * 对外发送类调用节流：按后台配置的每秒请求上限（默认 3 请求/秒，与 Jk 实测一致）
     * 控制 sendMessage / editMessageText 的最小发送间隔，避免触发 Telegram 限流。
     * answerCallbackQuery 不计入节流。
     */
    private void throttleOutgoing() {
        int perSecond = settingService.getInt(SettingKeyConstants.BOT_RATE_LIMIT_PER_SECOND,
                Integer.parseInt(SettingKeyConstants.DEFAULT_RATE_LIMIT_PER_SECOND_STR));
        if (perSecond <= 0) {
            return;
        }
        long minIntervalMillis = 1000L / perSecond;
        synchronized (throttleLock) {
            long now = System.currentTimeMillis();
            long waitMillis = minIntervalMillis - (now - lastSendAtMillis);
            if (waitMillis > 0) {
                try {
                    Thread.sleep(waitMillis);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            lastSendAtMillis = System.currentTimeMillis();
        }
    }

    private TelegramApiResponse postMethod(String method, Map<String, Object> payload) {
        final String token;
        try {
            token = settingService.getSecret(SettingKeyConstants.BOT_TOKEN);
        } catch (IllegalStateException e) {
            // 密钥解密失败（密钥已更换或数据损坏）：不抛异常、不静默丢弃，
            // 记一条不含密钥值的错误日志并返回明确的失败响应，调用方按失败处理。
            log.error("调用 Telegram API '{}' 失败：{} 解密失败（可能密钥已更换或数据损坏），请在后台重新填写该密钥",
                    method, SettingKeyConstants.BOT_TOKEN);
            return new TelegramApiResponse(false, MessageConstants.ERR_TELEGRAM_REQUEST_FAILED,
                    TelegramApiConstants.HTTP_INTERNAL_ERROR, null);
        }
        if (token.isBlank()) {
            log.debug("跳过 Telegram API 调用 '{}'：Bot Token 尚未配置", method);
            return new TelegramApiResponse(false, MessageConstants.ERR_BOT_TOKEN_NOT_CONFIGURED,
                    TelegramApiConstants.HTTP_BAD_REQUEST, null);
        }

        // 注意：日志中禁止打印包含明文 Bot Token 的完整 URL
        String url = apiBaseUrl + TelegramApiConstants.BOT_PATH_PREFIX + token + "/" + method;
        try {
            RestClient client = buildRestClient();
            TelegramApiResponse response = client.post()
                    .uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(TelegramApiResponse.class);
            if (response == null) {
                return new TelegramApiResponse(false, MessageConstants.ERR_TELEGRAM_EMPTY_RESPONSE,
                        TelegramApiConstants.HTTP_INTERNAL_ERROR, null);
            }
            if (!response.ok()) {
                log.warn("Telegram API '{}' 返回错误 {}: {}", method, response.errorCode(), response.description());
            }
            return response;
        } catch (Exception e) {
            // 只记录异常类名，不把原始异常文本（含内部类名与可能的上游细节）返回给管理后台（见 L1）
            log.error("调用 Telegram API '{}' 失败: {}", method, e.getClass().getSimpleName());
            return new TelegramApiResponse(false, MessageConstants.ERR_TELEGRAM_REQUEST_FAILED,
                    TelegramApiConstants.HTTP_INTERNAL_ERROR, null);
        }
    }

    private TelegramApiResponse postMultipartMethod(String method, MultiValueMap<String, Object> form) {
        final String token;
        try {
            token = settingService.getSecret(SettingKeyConstants.BOT_TOKEN);
        } catch (IllegalStateException e) {
            log.error("调用 Telegram API '{}' 失败：{} 解密失败（可能密钥已更换或数据损坏），请在后台重新填写该密钥",
                    method, SettingKeyConstants.BOT_TOKEN);
            return new TelegramApiResponse(false, MessageConstants.ERR_TELEGRAM_REQUEST_FAILED,
                    TelegramApiConstants.HTTP_INTERNAL_ERROR, null);
        }
        if (token.isBlank()) {
            log.debug("跳过 Telegram API 调用 '{}'：Bot Token 尚未配置", method);
            return new TelegramApiResponse(false, MessageConstants.ERR_BOT_TOKEN_NOT_CONFIGURED,
                    TelegramApiConstants.HTTP_BAD_REQUEST, null);
        }

        // 日志中严禁打印包含明文 Bot Token 的完整请求 URL
        String url = apiBaseUrl + TelegramApiConstants.BOT_PATH_PREFIX + token + "/" + method;
        try {
            RestClient client = buildRestClient();
            TelegramApiResponse response = client.post()
                    .uri(url)
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(form)
                    .retrieve()
                    .body(TelegramApiResponse.class);
            if (response == null) {
                return new TelegramApiResponse(false, MessageConstants.ERR_TELEGRAM_EMPTY_RESPONSE,
                        TelegramApiConstants.HTTP_INTERNAL_ERROR, null);
            }
            if (!response.ok()) {
                log.warn("Telegram API '{}' 返回错误 {}: {}", method, response.errorCode(), response.description());
            }
            return response;
        } catch (Exception e) {
            log.error("调用 Telegram API '{}' 失败: {}", method, e.getClass().getSimpleName());
            return new TelegramApiResponse(false, MessageConstants.ERR_TELEGRAM_REQUEST_FAILED,
                    TelegramApiConstants.HTTP_INTERNAL_ERROR, null);
        }
    }

    private RestClient buildRestClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) Duration.ofSeconds(TelegramApiConstants.CONNECT_TIMEOUT_SECONDS).toMillis());
        factory.setReadTimeout((int) Duration.ofSeconds(TelegramApiConstants.READ_TIMEOUT_SECONDS).toMillis());

        if (settingService.getBoolean(SettingKeyConstants.BOT_PROXY_ENABLED, false)) {
            String host = settingService.getRaw(SettingKeyConstants.BOT_PROXY_HOST);
            int port = settingService.getInt(SettingKeyConstants.BOT_PROXY_PORT, TelegramApiConstants.DEFAULT_PROXY_PORT);
            if (!host.isBlank() && port > 0) {
                factory.setProxy(new Proxy(Proxy.Type.HTTP, new InetSocketAddress(host, port)));
            }
        }
        return RestClient.builder().requestFactory(factory).build();
    }
}
