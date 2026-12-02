package com.tgstore.repository;

import com.tgstore.model.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    /** 按商品名精确查找（演示目录按商品名幂等播种用） */
    Optional<Product> findByName(String name);

    List<Product> findByCategoryIdAndEnabledTrueOrderBySortOrderAscIdAsc(Long categoryId);

    List<Product> findByCategoryIdOrderBySortOrderAscIdAsc(Long categoryId);

    List<Product> findAllByOrderBySortOrderAscIdAsc();

    long countByCategoryId(Long categoryId);
}
