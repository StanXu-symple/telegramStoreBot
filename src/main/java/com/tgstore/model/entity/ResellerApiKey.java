package com.tgstore.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * 分销商 API 密钥实体。
 * <p>用户在机器人“API 权限”页生成调用密钥，用于调用对外分销商 API。
 * 密钥原文仅在生成当时展示一次，数据库只存 HMAC-SHA-256 摘要（pepper 见
 * {@code RESELLER_KEY_PEPPER} 环境变量）与固定前缀 {@code tgk_}（展示用，
 * 不含密钥随机部分），原文不落库。密钥可设过期时间，到期后调用一律拒绝。</p>
 */
@Entity
@Table(name = "reseller_api_key")
public class ResellerApiKey {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 持有人用户主键 ID（tg_user.id） */
    @Column(name = "tg_user_id", nullable = false)
    private Long tgUserId;

    /** 密钥 SHA-256 / HMAC-SHA-256 十六进制摘要（小写），用于调用时比对 */
    @Column(name = "key_hash", nullable = false, unique = true)
    private String keyHash;

    /** 密钥固定前缀（展示用，仅 tgk_，不含密钥随机部分） */
    @Column(name = "key_prefix", nullable = false)
    private String keyPrefix;

    /** 密钥备注名称 */
    @Column(name = "name")
    private String name;

    /** 是否启用（停用后调用一律拒绝） */
    @Column(name = "enabled", nullable = false)
    private Boolean enabled = true;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    /** 过期时间（为空表示永不过期；到期后调用一律拒绝） */
    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    /** 最近一次成功调用时间 */
    @Column(name = "last_used_at")
    private LocalDateTime lastUsedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getTgUserId() {
        return tgUserId;
    }

    public void setTgUserId(Long tgUserId) {
        this.tgUserId = tgUserId;
    }

    public String getKeyHash() {
        return keyHash;
    }

    public void setKeyHash(String keyHash) {
        this.keyHash = keyHash;
    }

    public String getKeyPrefix() {
        return keyPrefix;
    }

    public void setKeyPrefix(String keyPrefix) {
        this.keyPrefix = keyPrefix;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Boolean getEnabled() {
        return enabled;
    }

    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }

    public LocalDateTime getLastUsedAt() {
        return lastUsedAt;
    }

    public void setLastUsedAt(LocalDateTime lastUsedAt) {
        this.lastUsedAt = lastUsedAt;
    }
}
