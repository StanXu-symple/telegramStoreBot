package com.tgstore.telegram;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Map;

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

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TelegramApiResponse(
            boolean ok,
            String description,
            @JsonProperty("error_code") Integer errorCode,
            Map<String, Object> result
    ) {
    }
}
