package com.tgstore.repository;

import com.tgstore.model.entity.ProductDetail;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 商品扩展信息仓储。
 */
public interface ProductDetailRepository extends JpaRepository<ProductDetail, Long> {
}
