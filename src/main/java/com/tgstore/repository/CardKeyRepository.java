package com.tgstore.repository;

import com.tgstore.model.entity.CardKey;
import com.tgstore.model.enums.CardKeyStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CardKeyRepository extends JpaRepository<CardKey, Long> {

    long countByProductIdAndStatus(Long productId, CardKeyStatus status);

    long countByProductId(Long productId);

    List<CardKey> findByProductIdAndStatusOrderByIdAsc(Long productId, CardKeyStatus status, Pageable pageable);

    List<CardKey> findByProductIdOrderByIdDesc(Long productId);

    List<CardKey> findByOrderId(Long orderId);
}
