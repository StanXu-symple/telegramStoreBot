package com.tgstore.telegram;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

public final class TelegramDtos {

    private TelegramDtos() {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Update(
            @JsonProperty("update_id") Long updateId,
            Message message,
            @JsonProperty("callback_query") CallbackQuery callbackQuery
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Message(
            @JsonProperty("message_id") Long messageId,
            TgApiUser from,
            Chat chat,
            String text,
            String caption,
            List<PhotoSize> photo
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PhotoSize(
            @JsonProperty("file_id") String fileId
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CallbackQuery(
            String id,
            TgApiUser from,
            Message message,
            String data
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TgApiUser(
            Long id,
            String username,
            @JsonProperty("first_name") String firstName,
            @JsonProperty("last_name") String lastName
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Chat(
            Long id,
            String type
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record InlineKeyboardMarkup(
            @JsonProperty("inline_keyboard") List<List<InlineKeyboardButton>> inlineKeyboard
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record InlineKeyboardButton(
            String text,
            @JsonProperty("callback_data") String callbackData,
            String url
    ) {
        public static InlineKeyboardButton callback(String text, String callbackData) {
            return new InlineKeyboardButton(text, callbackData, null);
        }

        public static InlineKeyboardButton link(String text, String url) {
            return new InlineKeyboardButton(text, null, url);
        }
    }

    /**
     * Telegram Bot API 通用响应。
     * <p>result 的 JSON 形态因方法而异：setWebhook / deleteWebhook 返回布尔值
     * {@code true}，getMe / getWebhookInfo / sendMessage 等返回对象。
     * 因此 result 使用 JsonNode 而非 Map，避免布尔结果反序列化失败（见 H4：
     * 旧版 Map 类型导致 setWebhook 明明已注册成功、后台却总报失败）。</p>
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TelegramApiResponse(
            boolean ok,
            String description,
            @JsonProperty("error_code") Integer errorCode,
            JsonNode result
    ) {
    }
}
