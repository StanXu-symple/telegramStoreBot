package com.tgstore.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * 用户偏好设置实体。
 * <p>与 tg_user 表一对一扩展（避免对既有表做 ALTER），存放语言选择与通知开关。</p>
 */
@Entity
@Table(name = "user_preference")
public class UserPreference {

    /** 用户主键 ID（与 tg_user.id 对应） */
    @Id
    @Column(name = "tg_user_id", nullable = false)
    private Long tgUserId;

    /** 界面语言代码，如 zh-Hans / en / ru / ja / es / it / ur */
    @Column(name = "language_code")
    private String languageCode;

    /** 是否接收商城广播通知（补货、降价、闪购） */
    @Column(name = "notifications_enabled", nullable = false)
    private Boolean notificationsEnabled = true;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public Long getTgUserId() {
        return tgUserId;
    }

    public void setTgUserId(Long tgUserId) {
        this.tgUserId = tgUserId;
    }

    public String getLanguageCode() {
        return languageCode;
    }

    public void setLanguageCode(String languageCode) {
        this.languageCode = languageCode;
    }

    public Boolean getNotificationsEnabled() {
        return notificationsEnabled;
    }

    public void setNotificationsEnabled(Boolean notificationsEnabled) {
        this.notificationsEnabled = notificationsEnabled;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
