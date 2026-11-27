package com.tgstore.repository;

import com.tgstore.model.entity.StoreOrder;
import com.tgstore.model.enums.OrderStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface StoreOrderRepository extends JpaRepository<StoreOrder, Long> {

    Optional<StoreOrder> findByOrderNo(String orderNo);

    List<StoreOrder> findByTgUserIdOrderByCreatedAtDesc(Long tgUserId, Pageable pageable);

    List<StoreOrder> findAllByOrderByCreatedAtDesc();

    List<StoreOrder> findByStatusOrderByCreatedAtDesc(OrderStatus status);

    List<StoreOrder> findByStatusAndExpiresAtBefore(OrderStatus status, LocalDateTime now);

    long countByStatus(OrderStatus status);

    long countByCreatedAtGreaterThanEqual(LocalDateTime start);

    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM StoreOrder o " +
            "WHERE o.status IN :statuses AND o.orderType = com.tgstore.model.enums.OrderType.PRODUCT")
    BigDecimal sumSalesAmount(@Param("statuses") List<OrderStatus> statuses);

    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM StoreOrder o " +
            "WHERE o.status IN :statuses AND o.orderType = com.tgstore.model.enums.OrderType.PRODUCT " +
            "AND o.createdAt >= :since")
    BigDecimal sumSalesAmountSince(@Param("statuses") List<OrderStatus> statuses, @Param("since") LocalDateTime since);
}
