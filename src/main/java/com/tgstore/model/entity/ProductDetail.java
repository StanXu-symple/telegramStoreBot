package com.tgstore.model.entity;

import com.tgstore.model.enums.ProductForm;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * 商品扩展信息实体。
 * <p>与 product 表一对一扩展（避免对既有表做 ALTER），存放 Jk Digital 风格的
 * 商品规格信息：发货形态（账号 / CDK / Slot / 链接 / Key / 卡密）、保修期与
 * 时长说明。商品名本身同样承载规格，管理后台录入商品时可同步填写本表。</p>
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
