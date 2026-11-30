package com.tgstore.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * 用户邀请关系实体。
 * <p>记录“谁通过谁的邀请链接进店”：被邀请人首次使用 start=ref_&lt;邀请人 Telegram ID&gt;
 * 进店时建档。一个用户只记录首次邀请人，后续重复进店不再改写。</p>
 */
@Entity
@Table(name = "user_referral")
public class UserReferral {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 被邀请人的用户主键 ID（tg_user.id），唯一 */
    @Column(name = "tg_user_id", nullable = false, unique = true)
    private Long tgUserId;

    /** 邀请人的用户主键 ID（tg_user.id） */
    @Column(name = "referrer_tg_user_id", nullable = false)
    private Long referrerTgUserId;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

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

    public Long getReferrerTgUserId() {
        return referrerTgUserId;
    }

    public void setReferrerTgUserId(Long referrerTgUserId) {
        this.referrerTgUserId = referrerTgUserId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
