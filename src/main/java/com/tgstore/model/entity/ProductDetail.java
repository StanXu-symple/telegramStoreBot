package com.tgstore.model.entity;

import com.tgstore.model.enums.CardDispatchMode;
import com.tgstore.model.enums.ProductForm;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * 商品扩展规格与发货设置实体。
 * <p>与 {@code product} 表一对一扩展，承载商品规格属性（时长、保修）以及「发货设置」标签页配置项：
 * 发货形态（账号 / CDK / Slot / 链接 / Key / 卡密）、自动出卡顺序（旧卡先发 / 随机发卡 / 新卡先发）
 * 与发货留言说明。</p>
 */
@Entity
@Table(name = "product_detail")
public class ProductDetail {

    /** 商品主键 ID（与 product.id 对应） */
    @Id
    @Column(name = "product_id", nullable = false)
    private Long productId;

    /** 发货形态 */
    @Enumerated(EnumType.STRING)
    @Column(name = "form")
    private ProductForm form;

    /** 保修说明，如 full warranty / 1-Day / 28 天，空表示无保修说明 */
    @Column(name = "warranty")
    private String warranty;

    /** 时长说明，如 1 个月 / 12 个月 / 2 年，空表示不展示 */
    @Column(name = "duration")
    private String duration;

    /** 自动出卡顺序（默认 FIFO 旧卡先发） */
    @Enumerated(EnumType.STRING)
    @Column(name = "card_dispatch_mode")
    private CardDispatchMode cardDispatchMode = CardDispatchMode.FIFO;

    /** 发货留言（买家完成付款提取卡密时附带展示的使用说明/激活引导，为空表示不附带） */
    @Column(name = "delivery_message")
    private String deliveryMessage;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long productId) {
        this.productId = productId;
    }

    public ProductForm getForm() {
        return form;
    }

    public void setForm(ProductForm form) {
        this.form = form;
    }

    public String getWarranty() {
        return warranty;
    }

    public void setWarranty(String warranty) {
        this.warranty = warranty;
    }

    public String getDuration() {
        return duration;
    }

    public void setDuration(String duration) {
        this.duration = duration;
    }

    public CardDispatchMode getCardDispatchMode() {
        return cardDispatchMode;
    }

    public void setCardDispatchMode(CardDispatchMode cardDispatchMode) {
        this.cardDispatchMode = cardDispatchMode;
    }

    /**
     * 获取生效的自动出卡顺序：历史记录未配置时默认回退为 {@link CardDispatchMode#FIFO}（旧卡先发）。
     *
     * @return 非空的自动出卡顺序枚举
     */
    public CardDispatchMode getEffectiveCardDispatchMode() {
        return cardDispatchMode != null ? cardDispatchMode : CardDispatchMode.FIFO;
    }

    public String getDeliveryMessage() {
        return deliveryMessage;
    }

    public void setDeliveryMessage(String deliveryMessage) {
        this.deliveryMessage = deliveryMessage;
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
