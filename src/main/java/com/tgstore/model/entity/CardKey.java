package com.tgstore.model.entity;

import com.tgstore.model.enums.CardKeyStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * 商品卡密库存实体（参考 acg-faka 卡密表设计，支持备注信息、锁定/解锁与订单溯源）。
 */
@Entity
@Table(name = "card_key")
public class CardKey {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    // TODO(H5, follow-up): card_content 仍为明文存储。待 secrets agent 的 SecretCrypto
    // 落地后，用 JPA AttributeConverter 做字段级 AES-256-GCM 加密（信封格式
    // v1:<base64(iv)>:<base64(ciphertext+tag)>，密钥只从 SECRET_ENCRYPTION_KEY
    // 环境变量读取），并做一次启动期明文值原地加密迁移。本轮未做的原因：与并行
    // 进行的 SecretCrypto 归属冲突（同名类合并风险）、无 JDK 可验证转换器与
    // 迁移行为；半实现比不实现更危险，故只留此标记，不做任何部分加密。
    @Column(name = "card_content", nullable = false)
    private String cardContent;

    /** 卡密备注信息（可选，如进货批次号、面值标记、供应商备注等） */
    @Column(name = "note")
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private CardKeyStatus status = CardKeyStatus.AVAILABLE;

    @Column(name = "order_id")
    private Long orderId;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "sold_at")
    private LocalDateTime soldAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long productId) {
        this.productId = productId;
    }

    public String getCardContent() {
        return cardContent;
    }

    public void setCardContent(String cardContent) {
        this.cardContent = cardContent;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public CardKeyStatus getStatus() {
        return status;
    }

    public void setStatus(CardKeyStatus status) {
        this.status = status;
    }

    public Long getOrderId() {
        return orderId;
    }

    public void setOrderId(Long orderId) {
        this.orderId = orderId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getSoldAt() {
        return soldAt;
    }

    public void setSoldAt(LocalDateTime soldAt) {
        this.soldAt = soldAt;
    }
}
