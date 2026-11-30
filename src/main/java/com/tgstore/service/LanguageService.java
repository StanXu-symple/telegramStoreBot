package com.tgstore.service;

import com.tgstore.constant.MessageConstants;
import com.tgstore.model.entity.UserPreference;
import com.tgstore.repository.UserPreferenceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 多语言服务。
 * <p>支持 Jk Digital 实测的 7 种语言切换（en / ru / zh-Hans / ja / es / it / ur）。
 * 完整文案翻译量较大，本期先搭切换框架：语言选择持久化到 user_preference，
 * 主菜单与核心页面的关键文案提供中英文对照，其余文案暂用中文并随后续版本补全。</p>
 */
@Service
public class LanguageService {

    /** 支持的语言代码（与 Jk /language 返回的 7 种一致） */
    public static final List<String> SUPPORTED_LANGUAGES = List.of("en", "ru", "zh-Hans", "ja", "es", "it", "ur");

    /** 语言代码到展示名称的映射 */
    public static final List<String> SUPPORTED_LANGUAGE_NAMES = List.of(
            "English", "Русский", "简体中文", "日本語", "Español", "Italiano", "اردو");

    private final UserPreferenceRepository userPreferenceRepository;

    public LanguageService(UserPreferenceRepository userPreferenceRepository) {
        this.userPreferenceRepository = userPreferenceRepository;
    }

    /**
     * 查询用户当前语言，未设置时返回默认中文。
     *
     * @param tgUserId 用户主键 ID
     * @return 语言代码
     */
    public String getLanguage(Long tgUserId) {
        return userPreferenceRepository.findById(tgUserId)
                .map(UserPreference::getLanguageCode)
                .filter(code -> code != null && SUPPORTED_LANGUAGES.contains(code))
                .orElse(MessageConstants.DEFAULT_LANGUAGE_CODE);
    }

    /**
     * 切换用户语言（仅接受支持列表内的语言代码）。
     *
     * @param tgUserId     用户主键 ID
     * @param languageCode 目标语言代码
     * @return 是否切换成功
     */
    @Transactional
    public boolean setLanguage(Long tgUserId, String languageCode) {
        if (languageCode == null || !SUPPORTED_LANGUAGES.contains(languageCode)) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        UserPreference preference = userPreferenceRepository.findById(tgUserId).orElseGet(UserPreference::new);
        if (preference.getCreatedAt() == null) {
            preference.setTgUserId(tgUserId);
            preference.setCreatedAt(now);
        }
        preference.setLanguageCode(languageCode);
        preference.setUpdatedAt(now);
        userPreferenceRepository.save(preference);
        return true;
    }

    /**
     * 查询用户是否开启公告通知，未设置时默认开启。
     *
     * @param tgUserId 用户主键 ID
     * @return 是否接收公告通知
     */
    public boolean notificationsEnabled(Long tgUserId) {
        return userPreferenceRepository.findById(tgUserId)
                .map(UserPreference::getNotificationsEnabled)
                .orElse(true);
    }

    /**
     * 切换用户公告通知开关。
     *
     * @param tgUserId 用户主键 ID
     * @return 切换后的开关状态
     */
    @Transactional
    public boolean toggleNotifications(Long tgUserId) {
        boolean next = !notificationsEnabled(tgUserId);
        LocalDateTime now = LocalDateTime.now();
        UserPreference preference = userPreferenceRepository.findById(tgUserId).orElseGet(UserPreference::new);
        if (preference.getCreatedAt() == null) {
            preference.setTgUserId(tgUserId);
            preference.setCreatedAt(now);
        }
        preference.setNotificationsEnabled(next);
        preference.setUpdatedAt(now);
        userPreferenceRepository.save(preference);
        return next;
    }

    /**
     * 取语言展示名称。
     *
     * @param languageCode 语言代码
     * @return 展示名称，未知代码返回代码本身
     */
    public String languageDisplayName(String languageCode) {
        int index = SUPPORTED_LANGUAGES.indexOf(languageCode);
        return index >= 0 ? SUPPORTED_LANGUAGE_NAMES.get(index) : languageCode;
    }

    /**
     * 取关键文案的中英文对照（其余语言暂回落中文，随后续版本补全翻译）。
     * 本期仅覆盖主菜单九个按钮与返回按钮。
     *
     * @param key          文案键（与 MessageConstants 按钮常量同名）
     * @param languageCode 语言代码
     * @return 对应语言文案
     */
    public String t(String key, String languageCode) {
        if ("en".equals(languageCode)) {
            return switch (key) {
                case "BTN_SHOP" -> "🛍 Shop";
                case "BTN_MY_ORDERS" -> "📦 My Orders";
                case "BTN_WALLET" -> "💰 Wallet";
                case "BTN_NEWS" -> "📰 News";
                case "BTN_INVITE" -> "🎁 Invite & Earn";
                case "BTN_FAVORITES" -> "⭐ Favorites";
                case "BTN_HELP_SHORT" -> "❓ Help";
                case "BTN_API" -> "🔑 API Access";
                case "BTN_SETTINGS" -> "⚙️ Settings";
                case "BTN_BACK_HOME" -> "🏠 Home";
                default -> key;
            };
        }
        return switch (key) {
            case "BTN_SHOP" -> MessageConstants.BTN_SHOP;
            case "BTN_MY_ORDERS" -> MessageConstants.BTN_MY_ORDERS;
            case "BTN_WALLET" -> MessageConstants.BTN_WALLET;
            case "BTN_NEWS" -> MessageConstants.BTN_NEWS;
            case "BTN_INVITE" -> MessageConstants.BTN_INVITE;
            case "BTN_FAVORITES" -> MessageConstants.BTN_FAVORITES;
            case "BTN_HELP_SHORT" -> MessageConstants.BTN_HELP_SHORT;
            case "BTN_API" -> MessageConstants.BTN_API;
            case "BTN_SETTINGS" -> MessageConstants.BTN_SETTINGS;
            case "BTN_BACK_HOME" -> MessageConstants.BTN_BACK_HOME;
            default -> key;
        };
    }
}
