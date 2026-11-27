package com.tgstore.service;

/**
 * Decouples business services from Telegram API transport for user notifications.
 */
public interface TelegramNotifier {

    void notifyUser(Long telegramChatId, String htmlMessage);
}
