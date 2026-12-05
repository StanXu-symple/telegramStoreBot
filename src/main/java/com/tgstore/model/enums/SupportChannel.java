package com.tgstore.model.enums;

import com.tgstore.constant.SettingKeyConstants;

import java.util.Locale;
import java.util.Optional;

/**
 * 售后客服联系方式渠道枚举。
 * <p>Web 前台商城支持 QQ、微信、Telegram 三种渠道同时展示（均支持账号与二维码并存）；
 * Telegram 机器人侧严格隔离，仅暴露 {@link #TELEGRAM} 渠道配置。</p>
 */
public enum SupportChannel {

    /** QQ 客服渠道（支持 QQ 号/群号与二维码） */
    QQ(
            "qq",
            "QQ 客服",
            "QQ 号",
            SettingKeyConstants.SUPPORT_QQ_ENABLED,
            SettingKeyConstants.SUPPORT_QQ_ACCOUNT,
            SettingKeyConstants.SUPPORT_QQ_QRCODE
    ),

    /** 微信客服渠道（支持微信号与二维码） */
    WECHAT(
            "wechat",
            "微信客服",
            "微信号",
            SettingKeyConstants.SUPPORT_WECHAT_ENABLED,
            SettingKeyConstants.SUPPORT_WECHAT_ACCOUNT,
            SettingKeyConstants.SUPPORT_WECHAT_QRCODE
    ),

    /** Telegram 客服渠道（支持 @用户名/链接与二维码，Web 商城与 TG 机器人共用） */
    TELEGRAM(
            "telegram",
            "Telegram 客服",
            "Telegram",
            SettingKeyConstants.SUPPORT_TELEGRAM_ENABLED,
            SettingKeyConstants.SUPPORT_TELEGRAM_ACCOUNT,
            SettingKeyConstants.SUPPORT_TELEGRAM_QRCODE
    );

    /** URL 路径与文件名前缀标识（小写） */
    private final String code;

    /** 面向用户展示的中文渠道名称 */
    private final String label;

    /** 面向用户展示的账号字段简称 */
    private final String accountLabel;

    /** 系统配置表中的启用开关配置键 */
    private final String enabledKey;

    /** 系统配置表中的联系账号配置键 */
    private final String accountKey;

    /** 系统配置表中的二维码文件名配置键 */
    private final String qrCodeKey;

    SupportChannel(String code,
                   String label,
                   String accountLabel,
                   String enabledKey,
                   String accountKey,
                   String qrCodeKey) {
        this.code = code;
        this.label = label;
        this.accountLabel = accountLabel;
        this.enabledKey = enabledKey;
        this.accountKey = accountKey;
        this.qrCodeKey = qrCodeKey;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public String getAccountLabel() {
        return accountLabel;
    }

    public String getEnabledKey() {
        return enabledKey;
    }

    public String getAccountKey() {
        return accountKey;
    }

    public String getQrCodeKey() {
        return qrCodeKey;
    }

    /**
     * 按渠道路径编码（忽略大小写）解析枚举项。
     *
     * @param rawCode 渠道编码（如 qq / wechat / telegram）
     * @return 匹配的渠道枚举，非法编码返回空
     */
    public static Optional<SupportChannel> fromCode(String rawCode) {
        if (rawCode == null || rawCode.isBlank()) {
            return Optional.empty();
        }
        String normalized = rawCode.trim().toLowerCase(Locale.ROOT);
        for (SupportChannel channel : values()) {
            if (channel.code.equals(normalized)) {
                return Optional.of(channel);
            }
        }
        return Optional.empty();
    }
}
