package com.tgstore.repository;

import com.tgstore.model.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Long> {

    List<Product> findByCategoryIdAndEnabledTrueOrderBySortOrderAscIdAsc(Long categoryId);

    List<Product> findByCategoryIdOrderBySortOrderAscIdAsc(Long categoryId);

    List<Product> findAllByOrderBySortOrderAscIdAsc();

    long countByCategoryId(Long categoryId);
}
