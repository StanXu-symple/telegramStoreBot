package com.tgstore.telegram;

import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.constant.TelegramApiConstants;
import com.tgstore.service.SystemSettingService;
import com.tgstore.telegram.TelegramDtos.Update;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

/**
 * Telegram Bot Webhook 推送接收入口控制器。
 */
@RestController
@RequestMapping(ApiPathConstants.TELEGRAM_BASE)
public class TelegramWebhookController {

    private static final Logger log = LoggerFactory.getLogger(TelegramWebhookController.class);

    private final SystemSettingService settingService;
    private final TelegramBotUpdateService updateService;

    public TelegramWebhookController(SystemSettingService settingService,
                                     TelegramBotUpdateService updateService) {
        this.settingService = settingService;
        this.updateService = updateService;
    }

    /**
     * 校验 Webhook Secret Token 并分发 Telegram 更新事件。
     * <p>Fail-closed：未配置 Webhook Secret 时一律拒绝（403），绝不放行无验签的推送。
     * 密钥解密失败时返回 503 并记一条不含密钥值的错误日志：静默丢弃更新会让排障
     * 只能看到“机器人不回复”，而 500 堆栈又会把异常细节暴露给调用方。</p>
     *
     * @param headerSecret 请求头中的密钥值
     * @param update       Telegram 更新体
     * @return 处理应答 JSON
     */
    @PostMapping(ApiPathConstants.TELEGRAM_WEBHOOK_SUB)
    public ResponseEntity<Map<String, Object>> receiveWebhook(
            @RequestHeader(value = TelegramApiConstants.HEADER_SECRET_TOKEN, required = false) String headerSecret,
            @RequestBody(required = false) Update update) {
        final String expectedSecret;
        try {
            expectedSecret = settingService.getSecret(SettingKeyConstants.BOT_WEBHOOK_SECRET);
        } catch (IllegalStateException e) {
            log.error("拒绝 Telegram Webhook 请求：{} 解密失败（可能密钥已更换或数据损坏），"
                    + "请在后台重新填写该密钥", SettingKeyConstants.BOT_WEBHOOK_SECRET);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                    TelegramApiConstants.FIELD_OK, false,
                    TelegramApiConstants.FIELD_ERROR, TelegramApiConstants.ERROR_INVALID_SECRET_TOKEN
            ));
        }
        if (expectedSecret.isBlank()) {
            log.warn("拒绝 Telegram Webhook 请求：Webhook Secret 尚未配置");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    TelegramApiConstants.FIELD_OK, false,
                    TelegramApiConstants.FIELD_ERROR, TelegramApiConstants.ERROR_INVALID_SECRET_TOKEN
            ));
        }
        // 使用常量时间比较防止密钥被时序探测
        if (headerSecret == null || !MessageDigest.isEqual(
                expectedSecret.getBytes(StandardCharsets.UTF_8),
                headerSecret.getBytes(StandardCharsets.UTF_8))) {
            log.warn("拒绝非法 Telegram Webhook 请求：Secret Token 校验未通过");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    TelegramApiConstants.FIELD_OK, false,
                    TelegramApiConstants.FIELD_ERROR, TelegramApiConstants.ERROR_INVALID_SECRET_TOKEN
            ));
        }

        if (update != null) {
            try {
                updateService.handleUpdate(update);
            } catch (Exception e) {
                log.error("处理 Telegram Update {} 时发生未捕获异常", update.updateId(), e);
            }
        }
        return ResponseEntity.ok(Map.of(TelegramApiConstants.FIELD_OK, true));
    }
}
